package com.nayze.studio.secret

/** Enkripsi nilai secret. Implementasi Android memakai Keystore. */
interface SecretCipher {
    fun encrypt(plain: String): String
    fun decrypt(payload: String): String
}

class SecretUnavailableException(val name: String) :
    Exception("Secret '$name' tidak bisa dibuka. Kunci enkripsi mungkin sudah hilang.")
