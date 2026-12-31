package eg.eldabaa.tube.core

/**
 * فولدر تحديثات واحد على درايف عمرو: ملفات بالاسم Tube-<النسخة>-vc<الرقم>-<sha256>.apk.
 * القاعدة: مستحيل نسخة أقدم. «أحدث نسخة» بس لو الفولدر فيه نفس رقمك وبنفس بصمة ملفك؛ غير كده «تعذّر التحقق» ومن غير تنزيل.
 */
object UpdateFeed {
    const val FOLDER_ID = "19LOmLq04NkKrlObSjr6XXnyVTJ8ReAaG"
    private val NAME = Regex("""Tube-(\d{1,4}(?:\.\d{1,4}){1,3})-vc(\d{1,6})-([a-f0-9]{64})\.apk""")
    private val ID = Regex("""(?:entry-|/file/d/|[?&]id=)([A-Za-z0-9_-]{25,})""")

    sealed interface Result {
        data class Update(val code: Int, val name: String, val sha: String, val fileId: String) : Result {
            val url get() = "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
        }
        data object UpToDate : Result
        data class Unverified(val why: String) : Result
    }

    fun pick(page: String?, installedCode: Int, installedSha: () -> String?): Result {
        if (page.isNullOrBlank()) return Result.Unverified("empty")
        var bestCode = -1; var bestName = ""; var bestSha = ""; var bestId = ""; var clash = false
        for (m in NAME.findAll(page)) {
            val id = lastIdBefore(page, m.range.first) ?: continue
            val code = m.groupValues[2].toIntOrNull() ?: continue
            val sha = m.groupValues[3]
            when {
                code > bestCode -> { bestCode = code; bestName = m.groupValues[1]; bestSha = sha; bestId = id; clash = false }
                code == bestCode && sha != bestSha -> clash = true
            }
        }
        if (bestCode <= 0) return Result.Unverified("no-tube-file")
        if (clash) return Result.Unverified("clash")
        if (bestCode < installedCode) return Result.Unverified("feed-older")
        if (bestCode == installedCode) return if (installedSha() == bestSha) Result.UpToDate else Result.Unverified("same-code-other-sha")
        return Result.Update(bestCode, bestName, bestSha, bestId)
    }

    private fun lastIdBefore(t: String, end: Int): String? =
        ID.findAll(t.substring(maxOf(0, end - 4000), end)).map { it.groupValues[1] }.filter { it != FOLDER_ID }.lastOrNull()
}
