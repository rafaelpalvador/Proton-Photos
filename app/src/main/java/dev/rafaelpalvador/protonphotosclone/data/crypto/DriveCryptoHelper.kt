package dev.rafaelpalvador.protonphotosclone.data.crypto

import android.util.Base64
import me.proton.core.crypto.common.context.CryptoContext
import me.proton.core.crypto.common.pgp.PGPHeader
import me.proton.core.crypto.common.pgp.SessionKey
import me.proton.core.domain.entity.UserId
import me.proton.core.key.domain.decryptData
import me.proton.core.key.domain.useKeys
import me.proton.core.user.domain.repository.UserAddressRepository
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.withLock

/**
 * Criptografia do Drive usando o OpenPGP do Proton Core (me.proton.core:crypto).
 *
 * Hierarquia de chaves do volume de Fotos:
 * chave do endereco -> passphrase da share -> chave da share ->
 * passphrase do link raiz -> chave do link raiz (rootLinkKeyBytes) ->
 * passphrase de cada foto -> chave do no da foto -> chave de sessao do conteudo.
 *
 * Todas as chamadas ao GoOpenPGP passam por um lock: a biblioteca nativa
 * nao gosta de muitas threads ao mesmo tempo.
 */
@Singleton
class DriveCryptoHelper @Inject constructor(
    private val cryptoContext: CryptoContext,
    private val userAddressRepository: UserAddressRepository
) {
    private val cryptoLock = java.util.concurrent.locks.ReentrantLock(true)
    private val shareKeyCache = ConcurrentHashMap<String, ByteArray>()

    /** Descriptografa a chave da share com a chave do endereco do usuario. */
    suspend fun decryptShareKey(
        userId: UserId,
        shareKeyArmored: String,
        sharePassphraseArmored: String
    ): ByteArray {
        shareKeyCache[userId.id]?.let { return it }
        var lastError: Throwable? = null
        for (refresh in listOf(false, true)) {
            val addresses = userAddressRepository.getAddresses(userId, refresh)
                .filter { it.enabled && it.keys.isNotEmpty() }
                .sortedBy { it.order }
            for (address in addresses) {
                val attempt = runCatching {
                    cryptoLock.withLock {
                        val passphrase = address.useKeys(cryptoContext) {
                            decryptData(sharePassphraseArmored)
                        }
                        val unlocked = cryptoContext.pgpCrypto.unlock(shareKeyArmored, passphrase)
                        val bytes = unlocked.value.copyOf()
                        unlocked.close()
                        bytes
                    }
                }
                if (attempt.isSuccess) {
                    val keyBytes = attempt.getOrThrow()
                    shareKeyCache[userId.id] = keyBytes
                    return keyBytes
                }
                lastError = attempt.exceptionOrNull()
            }
        }
        throw lastError ?: IllegalStateException("Nenhum endereco conseguiu abrir a chave da share")
    }

    /** Abre a chave de um no (link raiz ou foto) com a chave do pai. */
    fun decryptNodeKey(
        nodeKeyArmored: String,
        nodePassphraseArmored: String,
        parentKeyBytes: ByteArray
    ): ByteArray = cryptoLock.withLock {
        require(nodeKeyArmored.isNotBlank()) { "NodeKey vazio" }
        require(nodePassphraseArmored.isNotBlank()) { "NodePassphrase vazio" }
        val passphrase = cryptoContext.pgpCrypto.decryptData(nodePassphraseArmored, parentKeyBytes)
        val unlocked = cryptoContext.pgpCrypto.unlock(nodeKeyArmored, passphrase)
        val bytes = unlocked.value.copyOf()
        unlocked.close()
        bytes
    }

    fun decryptLinkName(encryptedNameArmored: String, nodeKeyBytes: ByteArray): String? =
        cryptoLock.withLock {
            if (encryptedNameArmored.isBlank()) return@withLock null
            runCatching {
                String(
                    cryptoContext.pgpCrypto.decryptData(encryptedNameArmored, nodeKeyBytes),
                    Charsets.UTF_8
                )
            }.getOrElse {
                runCatching {
                    cryptoContext.pgpCrypto.decryptText(encryptedNameArmored, nodeKeyBytes)
                }.getOrNull()
            }
        }

    /** XAttr cifrado (EXIF, data, dimensoes) em JSON. */
    fun decryptXAttr(xAttrArmored: String, nodeKeyBytes: ByteArray): String? =
        cryptoLock.withLock {
            if (xAttrArmored.isBlank()) return@withLock null
            runCatching {
                cryptoContext.pgpCrypto.decryptText(xAttrArmored, nodeKeyBytes)
            }.getOrNull()
        }

    fun decryptSessionKey(contentKeyPacketBase64: String, nodeKeyBytes: ByteArray): SessionKey? =
        cryptoLock.withLock {
            if (contentKeyPacketBase64.isBlank()) return@withLock null
            runCatching {
                val packet = Base64.decode(contentKeyPacketBase64, Base64.DEFAULT)
                cryptoContext.pgpCrypto.decryptSessionKey(packet, nodeKeyBytes)
            }.getOrNull()
        }

    /** Descriptografa um bloco ou miniatura com a chave de sessao. */
    fun decryptWithSessionKey(sessionKey: SessionKey, data: ByteArray): ByteArray =
        cryptoLock.withLock {
            require(data.isNotEmpty()) { "Dados cifrados vazios" }
            cryptoContext.pgpCrypto.decryptData(data, sessionKey)
        }

    /** Bloco binario OpenPGP completo, aberto direto com a chave do no. */
    fun decryptBinaryBlock(data: ByteArray, nodeKeyBytes: ByteArray): ByteArray? =
        cryptoLock.withLock {
            if (data.size < 16) return@withLock null
            runCatching {
                val armored = cryptoContext.pgpCrypto.getArmored(data, PGPHeader.Message)
                cryptoContext.pgpCrypto.decryptData(armored, nodeKeyBytes)
            }.getOrNull()
        }

    // ---------- Upload ----------

    data class NewNodeKey(
        val nodeKeyArmored: String,
        val nodePassphraseArmored: String,
        val nodePassphraseSignature: String,
        val nodeKeyBytes: ByteArray,
        val nodeKeyPublicArmored: String
    )

    /**
     * Gera a chave de um novo arquivo: passphrase aleatoria cifrada para a
     * chave do pai, chave privada travada com ela e assinatura do endereco.
     */
    suspend fun generateNodeKey(
        userId: UserId,
        parentKeyBytes: ByteArray,
        parentPublicKeyArmored: String
    ): NewNodeKey {
        val signingKey = addressSigningKey(userId)
        return cryptoLock.withLock {
            // Passphrase em base64: outros clientes leem NodePassphrase como UTF-8.
            val passphrase = Base64.encodeToString(
                cryptoContext.pgpCrypto.generateRandomBytes(32), Base64.NO_WRAP
            ).toByteArray(Charsets.UTF_8)
            val nodeKeyArmored = cryptoContext.pgpCrypto.generateNewPrivateKey(
                "drive-key", "proton.me", passphrase
            )
            val unlocked = cryptoContext.pgpCrypto.unlock(nodeKeyArmored, passphrase)
            val keyBytes = unlocked.value.copyOf()
            unlocked.close()
            val passphraseArmored = cryptoContext.pgpCrypto.encryptData(
                passphrase, parentPublicKeyArmored
            )
            val signature = cryptoContext.pgpCrypto.signData(
                passphrase, signingKey.unlockedKeyBytes, null
            )
            NewNodeKey(
                nodeKeyArmored = nodeKeyArmored,
                nodePassphraseArmored = passphraseArmored,
                nodePassphraseSignature = signature,
                nodeKeyBytes = keyBytes,
                nodeKeyPublicArmored = cryptoContext.pgpCrypto.getPublicKey(nodeKeyArmored)
            )
        }
    }

    fun generateSessionKey(): SessionKey = cryptoLock.withLock {
        cryptoContext.pgpCrypto.generateNewSessionKey()
    }

    fun encryptSessionKey(sessionKey: SessionKey, nodePublicKeyArmored: String): String =
        cryptoLock.withLock {
            Base64.encodeToString(
                cryptoContext.pgpCrypto.encryptSessionKey(sessionKey, nodePublicKeyArmored),
                Base64.NO_WRAP
            )
        }

    /** Cifra um bloco de conteudo (ate 4 MiB) com a chave de sessao. */
    fun encryptBlock(sessionKey: SessionKey, plain: ByteArray): ByteArray =
        cryptoLock.withLock {
            cryptoContext.pgpCrypto.encryptData(plain, sessionKey)
        }

    fun encryptName(name: String, parentPublicKeyArmored: String): String =
        cryptoLock.withLock {
            cryptoContext.pgpCrypto.encryptData(
                name.toByteArray(Charsets.UTF_8), parentPublicKeyArmored
            )
        }

    fun encryptXAttr(xAttrJson: String, nodePublicKeyArmored: String): String =
        cryptoLock.withLock {
            cryptoContext.pgpCrypto.encryptText(xAttrJson, nodePublicKeyArmored)
        }

    /** Assinatura destacada com a chave primaria do endereco. */
    suspend fun signWithAddressKey(userId: UserId, data: ByteArray): String {
        val signingKey = addressSigningKey(userId)
        return cryptoLock.withLock {
            cryptoContext.pgpCrypto.signData(data, signingKey.unlockedKeyBytes, null)
        }
    }

    data class AddressSigningKey(
        val email: String,
        val addressId: String,
        val unlockedKeyBytes: ByteArray,
        val publicKeyArmored: String
    )

    /** Desbloqueia a chave primaria do endereco para assinar uploads. */
    suspend fun addressSigningKey(userId: UserId): AddressSigningKey {
        val address = primaryAddress(userId)
        val activeKeys = address.keys.filter {
            it.privateKey.isActive && it.privateKey.passphrase != null
        }
        val key = activeKeys.firstOrNull { it.privateKey.isPrimary }
            ?: activeKeys.firstOrNull()
            ?: error("Endereco sem chave ativa com passphrase")
        return cryptoLock.withLock {
            val plainPassphrase = cryptoContext.keyStoreCrypto.decrypt(key.privateKey.passphrase!!)
            val unlocked = cryptoContext.pgpCrypto.unlock(key.privateKey.key, plainPassphrase.array)
            plainPassphrase.close()
            val bytes = unlocked.value.copyOf()
            unlocked.close()
            AddressSigningKey(
                email = address.email,
                addressId = address.addressId.id,
                unlockedKeyBytes = bytes,
                publicKeyArmored = cryptoContext.pgpCrypto.getPublicKey(key.privateKey.key)
            )
        }
    }

    /** Assinatura cifrada de um bloco, como o Drive espera no EncSignature. */
    fun signBlockEncrypted(
        sessionKey: SessionKey,
        blockHash: ByteArray,
        nodeKeyBytes: ByteArray
    ): String = cryptoLock.withLock {
        cryptoContext.pgpCrypto.encryptAndSignData(blockHash, sessionKey, nodeKeyBytes, null)
            .let { Base64.encodeToString(it, Base64.NO_WRAP) }
    }

    suspend fun primaryAddressEmail(userId: UserId): String = primaryAddress(userId).email

    suspend fun primaryAddressId(userId: UserId): String = primaryAddress(userId).addressId.id

    private suspend fun primaryAddress(userId: UserId) =
        userAddressRepository.getAddresses(userId, false)
            .filter { it.enabled && it.keys.isNotEmpty() }
            .sortedBy { it.order }
            .firstOrNull()
            ?: error("Conta sem endereco com chave ativa")

    /** Descriptografa um blob armored qualquer com a chave dada. */
    fun decryptDataBytes(armored: String, keyBytes: ByteArray): ByteArray =
        cryptoLock.withLock {
            cryptoContext.pgpCrypto.decryptData(armored, keyBytes)
        }

    fun publicKeyArmored(privateKeyArmored: String): String =
        cryptoLock.withLock {
            cryptoContext.pgpCrypto.getPublicKey(privateKeyArmored)
        }

    fun clearCache() {
        shareKeyCache.clear()
    }

    companion object {
        fun sha256Hex(data: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(data)
                .joinToString("") { "%02x".format(it) }

        fun sha256Base64(data: ByteArray): String =
            Base64.encodeToString(
                MessageDigest.getInstance("SHA-256").digest(data), Base64.NO_WRAP
            )

        /** Hash do nome como o Drive calcula: HMAC-SHA256 com a NodeHashKey do pai. */
        fun nameHash(name: String, nodeHashKeyBytes: ByteArray): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(nodeHashKeyBytes, "HmacSHA256"))
            return mac.doFinal(name.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }

        /** ContentHash da foto: HMAC-SHA256 da NodeHashKey raiz sobre o SHA-256 hex. */
        fun contentHash(sha256Hex: String, rootNodeHashKeyBytes: ByteArray): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(rootNodeHashKeyBytes, "HmacSHA256"))
            return mac.doFinal(sha256Hex.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }
    }
}

