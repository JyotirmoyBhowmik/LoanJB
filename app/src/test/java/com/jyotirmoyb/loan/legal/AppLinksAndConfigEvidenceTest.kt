package com.jyotirmoyb.loan.legal

import com.jyotirmoyb.loan.BuildConfig
import com.jyotirmoyb.loan.data.remote.REMOTE_CONFIG_BASE_URL
import com.jyotirmoyb.loan.data.remote.REMOTE_CONFIG_FILES
import com.jyotirmoyb.loan.data.remote.RemoteConfigValidator
import com.jyotirmoyb.loan.features.legal.AppLinks
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLinksAndConfigEvidenceTest {

    private fun resolveRepoFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("..", relativePath)
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `AppLinks constants use canonical loan_jyotirmoyb_com URLs and contain no github_io or placeholders`() {
        assertEquals("https://loan.jyotirmoyb.com/privacy", AppLinks.PRIVACY_POLICY_URL)
        assertEquals("https://loan.jyotirmoyb.com/terms", AppLinks.TERMS_OF_USE_URL)
        assertEquals("https://loan.jyotirmoyb.com/data-safety", AppLinks.DATA_SAFETY_URL)
        assertEquals("support@jyotirmoyb.com", AppLinks.SUPPORT_EMAIL)

        val allLinks = listOf(
            AppLinks.PRIVACY_POLICY_URL,
            AppLinks.TERMS_OF_USE_URL,
            AppLinks.DATA_SAFETY_URL,
            AppLinks.SUPPORT_EMAIL,
            REMOTE_CONFIG_BASE_URL
        )
        for (value in allLinks) {
            val lower = value.lowercase()
            assertFalse("Link '$value' must not contain github.io", lower.contains("github.io"))
            assertFalse("Link '$value' must not contain placeholder", lower.contains("placeholder"))
            assertFalse("Link '$value' must not contain example.com", lower.contains("example.com"))
            assertFalse("Link '$value' must not contain todo", lower.contains("todo"))
        }

        val appLinksSource = resolveRepoFile(
            "app/src/main/java/com/jyotirmoyb/loan/features/legal/AppLinks.kt"
        ).readText()
        val aboutScreenSource = resolveRepoFile(
            "app/src/main/java/com/jyotirmoyb/loan/features/legal/AboutAndLegalScreen.kt"
        ).readText()

        for ((name, src) in listOf("AppLinks.kt" to appLinksSource, "AboutAndLegalScreen.kt" to aboutScreenSource)) {
            val lower = src.lowercase()
            assertFalse("$name must not contain github.io", lower.contains("github.io"))
            assertFalse("$name must not contain placeholder", lower.contains("placeholder"))
            assertFalse("$name must not contain example.com", lower.contains("example.com"))
            assertFalse("$name must not contain todo", lower.contains("todo"))
        }
    }

    @Test
    fun `OFFICIAL_DATA_SOURCE_CREDITS includes clickable official government and regulatory URLs`() {
        val credits = com.jyotirmoyb.loan.features.legal.OFFICIAL_DATA_SOURCE_CREDITS
        assertTrue("Expected at least 8 official source credits", credits.size >= 8)
        for (credit in credits) {
            assertTrue("Credit ${credit.id} must use https", credit.officialUrl.startsWith("https://"))
            val path = java.net.URI(credit.officialUrl).path.orEmpty()
            assertTrue("Credit ${credit.id} must link to a specific page, not root '/'", path.length > 1)
        }
        val urls = credits.map { it.officialUrl }
        assertTrue(urls.any { it.contains("incometax.gov.in") })
        assertTrue(urls.any { it.contains("cbic-gst.gov.in") })
        assertTrue(urls.any { it.contains("indiapost.gov.in") })
        assertTrue(urls.any { it.contains("epfindia.gov.in") })
        assertTrue(urls.any { it.contains("pfrda.org.in") })
        assertTrue(urls.any { it.contains("maandhan.in") })
        assertTrue(urls.any { it.contains("pmaymis.gov.in") })
        assertTrue(urls.any { it.contains("rbi.org.in") })
    }

    @Test
    fun `docs privacy-policy_md and terms_md point to canonical website without stale copies or github_io`() {
        val privacyDoc = resolveRepoFile("docs/privacy-policy.md").readText()
        val termsDoc = resolveRepoFile("docs/terms.md").readText()

        assertTrue(privacyDoc.contains("https://loan.jyotirmoyb.com/privacy"))
        assertTrue(privacyDoc.contains("https://loan.jyotirmoyb.com/data-safety"))
        assertFalse(privacyDoc.lowercase().contains("github.io"))
        assertFalse(privacyDoc.lowercase().contains("placeholder"))

        assertTrue(termsDoc.contains("https://loan.jyotirmoyb.com/terms"))
        assertFalse(termsDoc.lowercase().contains("github.io"))
        assertFalse(termsDoc.lowercase().contains("placeholder"))
    }

    @Test
    fun `versionCode and versionName match single source of truth across BuildConfig, build_gradle_kts, and libs_versions_toml`() {
        val tomlText = resolveRepoFile("gradle/libs.versions.toml").readText()
        val gradleText = resolveRepoFile("app/build.gradle.kts").readText()

        val tomlCode = Regex("""appVersionCode\s*=\s*"(\d+)"""").find(tomlText)?.groupValues?.get(1)?.toInt()
        val tomlName = Regex("""appVersionName\s*=\s*"([^"]+)"""").find(tomlText)?.groupValues?.get(1)
        val gradleCode = Regex("""versionCode\s*=\s*(\d+)""").find(gradleText)?.groupValues?.get(1)?.toInt()
        val gradleName = Regex("""versionName\s*=\s*"([^"]+)"""").find(gradleText)?.groupValues?.get(1)

        assertEquals("BuildConfig.VERSION_CODE must match libs.versions.toml", tomlCode, BuildConfig.VERSION_CODE)
        assertEquals("BuildConfig.VERSION_NAME must match libs.versions.toml", tomlName, BuildConfig.VERSION_NAME)
        assertEquals("app/build.gradle.kts versionCode must match libs.versions.toml", tomlCode, gradleCode)
        assertEquals("app/build.gradle.kts versionName must match libs.versions.toml", tomlName, gradleName)
    }

    @Test
    fun `every item in remote-config and assets remote-config has a non-root official sourceUrl and one-line evidenceNote`() {
        for (fileName in REMOTE_CONFIG_FILES) {
            val rootFile = resolveRepoFile("remote-config/$fileName")
            val assetFile = resolveRepoFile("app/src/main/assets/remote-config/$fileName")

            val rootJson = rootFile.readText()
            val assetJson = assetFile.readText()
            assertEquals("remote-config/$fileName and assets/remote-config/$fileName must be identical", rootJson, assetJson)

            val doc = RemoteConfigValidator.parseAndValidate(rootJson).getOrThrow()
            val strictResult = RemoteConfigValidator.validateStrictEvidence(doc)
            assertTrue(
                "Strict evidence validation failed for $fileName: ${strictResult.exceptionOrNull()?.message}",
                strictResult.isSuccess
            )
        }
    }
}
