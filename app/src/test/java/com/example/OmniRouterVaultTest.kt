package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.security.KeystoreCipher
import com.example.data.vault.VaultRepository
import com.example.domain.model.AiProvider
import com.example.domain.model.BusinessProfile
import com.example.domain.model.MoneyMakerGeneratorType
import com.example.domain.model.SavedMoneyMakerOutput
import com.example.domain.model.VaultConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OmniRouterVaultTest {

    @Test
    fun backupJsonRoundTripPreservesKeysProfileAndSavedOutputs() {
        val repo = VaultRepository(ApplicationProvider.getApplicationContext())
        val config = VaultConfig(
            geminiKey = "test-gem-123",
            nvidiaKey = "test-nv-456",
            openRouterKey = "test-or-789",
            geminiModel = "gemini-2.5-flash-lite",
            nvidiaModel = "meta/llama-3.1-8b-instruct",
            openRouterModel = "openrouter/free",
            priorityOrder = listOf(AiProvider.OPENROUTER, AiProvider.GEMINI, AiProvider.NVIDIA_NIM),
        )
        val profile = BusinessProfile(
            businessName = "Brian Tucker (Tuckerstaken Tech & Digital Services)",
            taxStatus = "Registered Sole Proprietor (EIN: 85-2993379 — W-9 Ready)",
            serviceArea = "Martinsville & Henry County, VA (Local) / Nationwide (Remote)",
            paymentRails = "Tap-to-Pay (JIM), Cash App Business, Invoice / ACH",
            coreSkills = "Python & Termux Automation",
        )
        val outputs = listOf(
            SavedMoneyMakerOutput(
                generatorType = MoneyMakerGeneratorType.LOCAL_AD,
                title = "Tune-Up Ad",
                content = "## Fast PC Tune-Up $55",
                provider = AiProvider.GEMINI,
                modelUsed = "gemini-2.5-flash-lite",
            ),
        )

        val json = repo.exportBackupJson(
            config = config,
            includeKeys = true,
            businessProfile = profile,
            savedOutputs = outputs,
        )
        val restored = repo.parseBackupBundle(json).getOrThrow()

        assertEquals(config.priorityOrder, restored.vaultConfig.priorityOrder)
        assertEquals(config.geminiKey, restored.vaultConfig.geminiKey)
        assertEquals(config.nvidiaKey, restored.vaultConfig.nvidiaKey)
        assertEquals(config.openRouterKey, restored.vaultConfig.openRouterKey)
        assertNotNull(restored.businessProfile)
        assertEquals(profile.businessName, restored.businessProfile?.businessName)
        assertEquals(profile.taxStatus, restored.businessProfile?.taxStatus)
        assertEquals(1, restored.savedOutputs.size)
        assertEquals("Tune-Up Ad", restored.savedOutputs.first().title)
    }

    @Test
    fun backupJsonWithoutKeysRedactsSecrets() {
        val repo = VaultRepository(ApplicationProvider.getApplicationContext())
        val config = VaultConfig(
            geminiKey = "secret-gem",
            nvidiaKey = "secret-nv",
            openRouterKey = "secret-or",
        )
        val json = repo.exportBackupJson(config, includeKeys = false)
        assertFalse(json.contains("secret-gem"))
        assertFalse(json.contains("secret-nv"))
        assertFalse(json.contains("secret-or"))
    }

    @Test
    fun generatedDotEnvAndLauncherContainExpectedEndpointsAndPriority() {
        val repo = VaultRepository(ApplicationProvider.getApplicationContext())
        val config = VaultConfig(
            geminiKey = "g-key",
            nvidiaKey = "n-key",
            openRouterKey = "o-key",
            priorityOrder = listOf(AiProvider.NVIDIA_NIM, AiProvider.GEMINI, AiProvider.OPENROUTER),
        )

        val env = repo.generateDotEnv(config, includeKeys = true)
        assertTrue(env.contains("OMNIROUTER_PRIORITY=\"nvidia_nim,gemini,openrouter\""))
        assertTrue(env.contains("GEMINI_API_KEY=\"g-key\""))

        val sh = repo.generateTermuxLauncherSh(config)
        assertTrue(sh.contains("run_router.sh"))
        assertTrue(sh.contains("https://generativelanguage.googleapis.com/v1beta/models/"))
        assertTrue(sh.contains("https://integrate.api.nvidia.com/v1/chat/completions"))
        assertTrue(sh.contains("https://openrouter.ai/api/v1/chat/completions"))
        assertTrue(sh.contains("PRIORITY=(\"nvidia_nim\" \"gemini\" \"openrouter\")"))
    }

    @Test
    fun keystoreCipherRoundtripEncryptionAndDecryption() {
        val plain = "AIzaSySecretApiKey1234567890"
        val encrypted = KeystoreCipher.encrypt(plain)

        // Encrypted string must not match raw plaintext and must carry prefix
        assertFalse(encrypted == plain)
        assertTrue(encrypted.startsWith("enc_v1:") || encrypted.startsWith("enc_sw:"))

        val decrypted = KeystoreCipher.decrypt(encrypted)
        assertEquals(plain, decrypted)

        // Empty string handling
        assertEquals("", KeystoreCipher.encrypt(""))
        assertEquals("", KeystoreCipher.decrypt(""))
    }

    @Test
    fun vaultConfigModelForFallbackAndCustomization() {
        // When blank, modelFor returns provider default
        val defaultConfig = VaultConfig()
        assertEquals(AiProvider.GEMINI.defaultModel, defaultConfig.modelFor(AiProvider.GEMINI))
        assertEquals(AiProvider.NVIDIA_NIM.defaultModel, defaultConfig.modelFor(AiProvider.NVIDIA_NIM))
        assertEquals(AiProvider.OPENROUTER.defaultModel, defaultConfig.modelFor(AiProvider.OPENROUTER))

        // When customized, modelFor returns customized string
        val customConfig = VaultConfig(
            geminiModel = "gemini-2.0-pro-exp",
            nvidiaModel = "deepseek-ai/deepseek-r1",
            openRouterModel = "anthropic/claude-3.5-sonnet",
        )
        assertEquals("gemini-2.0-pro-exp", customConfig.modelFor(AiProvider.GEMINI))
        assertEquals("deepseek-ai/deepseek-r1", customConfig.modelFor(AiProvider.NVIDIA_NIM))
        assertEquals("anthropic/claude-3.5-sonnet", customConfig.modelFor(AiProvider.OPENROUTER))
    }

    @Test
    fun vaultConfigHasAnyKeyEvaluation() {
        val noKeys = VaultConfig()
        assertFalse(noKeys.hasAnyKey())

        val withGemini = VaultConfig(geminiKey = "gemini-test-key")
        assertTrue(withGemini.hasAnyKey())

        val withNim = VaultConfig(nvidiaKey = "nim-test-key")
        assertTrue(withNim.hasAnyKey())

        val withOpenRouter = VaultConfig(openRouterKey = "or-test-key")
        assertTrue(withOpenRouter.hasAnyKey())
    }
}

