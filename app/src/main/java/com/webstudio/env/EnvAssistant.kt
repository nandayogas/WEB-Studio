package com.webstudio.env

import com.webstudio.detection.EnvReference

/**
 * Environment Assistant (PRD 5.8). Daftar variabel hanya berasal dari referensi yang ditemukan di kode.
 * Nilai yang tidak ditemukan di profil ditandai belum terisi, bukan diisi tebakan.
 */
object EnvAssistant {
    fun check(references: List<EnvReference>, profile: EnvProfile): List<EnvCheck> {
        val byName = profile.vars.associateBy { it.name }
        return references.groupBy { it.name }
            .toSortedMap()
            .map { (name, refs) ->
                val v = byName[name]
                EnvCheck(
                    name = name,
                    configured = v != null && v.value.isNotBlank(),
                    sensitive = v?.secret ?: looksSecret(name),
                    sources = refs.map { "${it.file}:${it.line}" }.distinct(),
                )
            }
    }
}
