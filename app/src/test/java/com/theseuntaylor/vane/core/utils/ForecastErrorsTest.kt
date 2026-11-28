package com.theseuntaylor.vane.core.utils

import com.google.gson.JsonSyntaxException
import com.theseuntaylor.vane.R
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Ways the forecast error message could be wrong:
 * - No connection, a timeout or a failed DNS lookup says the service is down, not "offline".
 * - OkHttp's 504 for "offline with nothing cached" says the service is down.
 * - A real server error (500, 503, 404) says "offline", so the user checks their Wi-Fi for nothing.
 * - A response that couldn't be read is treated as a connection or server problem.
 */
class ForecastErrorsTest {

    private fun http(code: Int) = HttpException(Response.error<Any>(code, "".toResponseBody()))

    @Test
    fun `connection failures say offline`() {
        assertEquals(R.string.error_offline, IOException().forecastErrorMessage())
        assertEquals(R.string.error_offline, SocketTimeoutException().forecastErrorMessage())
        assertEquals(R.string.error_offline, UnknownHostException("api.open-meteo.com").forecastErrorMessage())
    }

    @Test
    fun `OkHttp's offline 504 says offline`() {
        assertEquals(R.string.error_offline, http(504).forecastErrorMessage())
    }

    @Test
    fun `other HTTP errors blame the forecast service`() {
        listOf(400, 404, 429, 500, 503).forEach {
            assertEquals("HTTP $it", R.string.error_forecast_service, http(it).forecastErrorMessage())
        }
    }

    @Test
    fun `anything else is a loading error`() {
        assertEquals(R.string.error_loading_forecasts, JsonSyntaxException("bad json").forecastErrorMessage())
        assertEquals(R.string.error_loading_forecasts, IllegalStateException().forecastErrorMessage())
    }
}
