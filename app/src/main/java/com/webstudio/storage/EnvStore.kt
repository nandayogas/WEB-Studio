package com.webstudio.storage

import com.webstudio.env.DotEnv
import com.webstudio.env.EnvProfile
import com.webstudio.env.EnvProfileKind
import com.webstudio.env.EnvVar
import com.webstudio.env.looksSecret
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Enkripsi nilai rahasia. Implementasi Android memakai Android Keystore; test memakai implementasi tiruan. */
interface SecretCipher {
    fun encrypt(plain: String): String
    fun decrypt(cipher: String): String
}

@Serializable
internal data class StoredVar(val name: String, val value: String, val secret: Boolean)

@Serializable
internal data class StoredEnv(val profiles: Map<String, List<StoredVar>> = emptyMap())

/**
 * Profil environment per project, disimpan di `projects/<id>/env.json`.
 * Nilai rahasia hanya ditulis dalam bentuk terenkripsi. Nilai biasa disimpan apa adanya.
 */
class EnvStore(private val storage: ProjectStorage, private val cipher: SecretCipher) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun load(projectId: String): Map<EnvProfileKind, EnvProfile> {
        val file = fileOf(projectId)
        val stored = if (file.isFile) {
            try {
                json.decodeFromString(StoredEnv.serializer(), file.readText())
            } catch (e: Exception) {
                throw IOException("env.json rusak, tidak bisa dibaca.", e)
            }
        } else {
            StoredEnv()
        }
        return EnvProfileKind.entries.associateWith { kind ->
            EnvProfile(
                kind,
                stored.profiles[kind.id].orEmpty().map { v -> toEnvVar(v) },
            )
        }
    }

    fun upsert(projectId: String, kind: EnvProfileKind, variable: EnvVar) {
        val all = load(projectId).toMutableMap()
        val current = all.getValue(kind).vars.filterNot { it.name == variable.name }
        all[kind] = EnvProfile(kind, current + variable)
        save(projectId, all)
    }

    fun remove(projectId: String, kind: EnvProfileKind, name: String) {
        val all = load(projectId).toMutableMap()
        all[kind] = EnvProfile(kind, all.getValue(kind).vars.filterNot { it.name == name })
        save(projectId, all)
    }

    /**
     * Mengimpor isi .env ke profil [kind]. Variabel yang namanya terlihat seperti rahasia ditandai secret.
     * Mengembalikan jumlah variabel yang diimpor.
     */
    fun importText(projectId: String, kind: EnvProfileKind, text: String): Int {
        val pairs = DotEnv.parse(text)
        if (pairs.isEmpty()) return 0
        val all = load(projectId).toMutableMap()
        var vars = all.getValue(kind).vars
        for ((name, value) in pairs) {
            val existing = vars.firstOrNull { it.name == name }
            val secret = existing?.secret == true || looksSecret(name)
            vars = vars.filterNot { it.name == name } + EnvVar(name, value, secret)
        }
        all[kind] = EnvProfile(kind, vars)
        save(projectId, all)
        return pairs.size
    }

    /** Ekspor .env. Nilai rahasia tidak ikut diekspor. */
    fun exportText(projectId: String, kind: EnvProfileKind): String =
        DotEnv.format(load(projectId).getValue(kind).vars)

    /** Satu rahasia yang gagal didekripsi hanya menandai variabel itu, tidak menggagalkan profil. */
    private fun toEnvVar(v: StoredVar): EnvVar {
        if (!v.secret) return EnvVar(v.name, v.value, false)
        return try {
            EnvVar(v.name, cipher.decrypt(v.value), true)
        } catch (e: Exception) {
            EnvVar(v.name, "", true, unreadable = true, cipherText = v.value)
        }
    }

    /** Variabel yang tidak terbaca dipertahankan dalam bentuk terenkripsi aslinya. */
    private fun storedValue(v: EnvVar): String = when {
        v.unreadable && v.cipherText != null -> v.cipherText
        v.secret -> cipher.encrypt(v.value)
        else -> v.value
    }

    private fun save(projectId: String, profiles: Map<EnvProfileKind, EnvProfile>) {
        val stored = StoredEnv(
            profiles = profiles.entries.associate { (kind, profile) ->
                kind.id to profile.vars.map { v ->
                    StoredVar(v.name, storedValue(v), v.secret)
                }
            },
        )
        val file = fileOf(projectId)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "env.json.tmp")
        tmp.writeText(json.encodeToString(StoredEnv.serializer(), stored))
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun fileOf(projectId: String): File = File(storage.projectDirectory(projectId), "env.json")
}
