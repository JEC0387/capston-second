package com.jeiu.fashionproject

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.jeiu.fashionproject.data.AuthStore
import com.jeiu.fashionproject.data.BackendApi
import com.jeiu.fashionproject.ui.screens.LoginScreen
import com.jeiu.fashionproject.ui.screens.MyPageScreen
import com.jeiu.fashionproject.ui.theme.FashionProjectTheme
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 포트폴리오용 실제 화면 캡처 (로그인 · 마이페이지 로그아웃 · 확인 창). 서버는 로컬 가짜 서버. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class PortfolioShotTest {
    @get:Rule val compose = createComposeRule()
    private val server = MockWebServer()
    private lateinit var previous: String
    private val out = File(System.getProperty("user.dir"), "build/portfolio-shots").apply { mkdirs() }

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                if (request.path?.startsWith("/api/auth/providers") == true)
                    MockResponse().setBody("""{"google":true,"kakao":true}""")
                else MockResponse().setResponseCode(404)
        }
        server.start()
        previous = BackendApi.BASE_URL
        BackendApi.BASE_URL = server.url("/").toString().trimEnd('/')
    }
    @After fun stop() { BackendApi.BASE_URL = previous; setAccount(null); server.shutdown() }

    @Suppress("UNCHECKED_CAST")
    private fun setAccount(a: AuthStore.Account?) {
        val f = AuthStore::class.java.getDeclaredField("_account").apply { isAccessible = true }
        (f.get(AuthStore) as MutableStateFlow<AuthStore.Account?>).value = a
    }
    private fun save(node: SemanticsNodeInteraction, name: String) {
        val bmp = node.captureToImage().asAndroidBitmap()
        File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun loginScreen() {
        setAccount(null)
        compose.setContent { FashionProjectTheme { LoginScreen(onDone = {}) } }
        runCatching { compose.waitUntil(8_000) { runCatching { compose.onNodeWithText("카카오로 계속하기").assertIsEnabled() }.isSuccess } }
        compose.waitForIdle()
        save(compose.onRoot(), "login.png")
    }

    @Test fun myPageLogout() {
        setAccount(AuthStore.Account("", "정의찬", AuthStore.Provider.KAKAO))
        compose.setContent {
            FashionProjectTheme { MyPageScreen(onStyleAnalysis = {}, onStyleSuggestion = {}, onBodyAnalysis = {}) }
        }
        compose.waitForIdle()
        save(compose.onRoot(), "mypage_top.png")
        compose.onNodeWithTag("myLogout").performScrollTo()
        compose.waitForIdle()
        save(compose.onRoot(), "mypage_logout.png")
        compose.onNodeWithTag("myLogout").performClick()
        compose.waitForIdle()
        save(compose.onNode(isDialog()), "logout_dialog.png")
    }
}
