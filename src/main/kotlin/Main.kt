import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.security.cert.X509Certificate
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val REQUEST_URL = "https://gigachat.devices.sberbank.ru/api/v1/chat/completions"

val json = Json { ignoreUnknownKeys = true }

fun main() {
    print("Введите запрос: ")
    val prompt = readln()
    val authenticator = Authenticator()

    runBlocking {
        val client = createHttpClient()
        try {
            val token = authenticator.getToken()

            println("===== Temp 0 =====")
            println(
                getChatResponse(
                    client = client,
                    token = token,
                    prompt = prompt,
                    systemRole = "используй в ответе только текст, без разметки",
                    temperature = 0f,
                )
            )

            println("===== Temp 0.9 =====")
            println(
                getChatResponse(
                    client = client,
                    token = token,
                    prompt = prompt,
                    systemRole = "используй в ответе только текст, без разметки",
                    temperature = 0.9f,
                )
            )

            println("===== Temp 1.6 =====")
            println(
                getChatResponse(
                    client = client,
                    token = token,
                    prompt = prompt,
                    systemRole = "используй в ответе только текст, без разметки",
                    temperature = 1.6f,
                )
            )

        } catch (e: Exception) {
            println("Request failed: ${e.message}")
        } finally {
            client.close()
        }
    }
}

fun createHttpClient(): HttpClient {
    // Создаём TrustManager, который доверяет всем сертификатам
    val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    })

    return HttpClient(CIO) {
        engine {
            // Настраиваем HTTPS с отключённой проверкой
            https {
                trustManager = trustAllCerts[0] as X509TrustManager
            }
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 300000
        }
    }
}

suspend fun getChatResponse(
    client: HttpClient,
    token: String,
    prompt: String,
    systemRole: String? = null,
    temperature: Float? = 1f,
): String {
    val systemMessage = if (systemRole != null) Message(Role.SYSTEM, systemRole) else null
    val messages = listOfNotNull(
        systemMessage,
        Message(Role.USER, prompt)
    )
    val chat = Chat(
        messages = messages,
        temperature = temperature,
    )
    val responseBody = client.post(REQUEST_URL) {
        contentType(ContentType.Application.Json)
        accept(ContentType.Application.Json)
        bearerAuth(token)
        setBody(json.encodeToString(chat))
    }.bodyAsText()
    val response = json.decodeFromString<Response>(responseBody)
    return response.choices.first().message.content
}
