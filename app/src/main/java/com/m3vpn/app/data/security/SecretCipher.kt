package com.m3vpn.app.data.security

data class EncryptedSecret(val ciphertext: ByteArray, val nonce: ByteArray)

interface SecretCipher {
    fun encrypt(plainText: String): EncryptedSecret
    fun decrypt(ciphertext: ByteArray, nonce: ByteArray): String
}
