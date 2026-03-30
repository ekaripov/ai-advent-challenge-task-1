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
            var start = System.currentTimeMillis()
            val response1 = getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                model = Model.GIGA_CHAT,
            )
            val time1 = System.currentTimeMillis() - start
            start = System.currentTimeMillis()
            val response2 = getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                model = Model.GIGA_CHAT_PRO
            )
            val time2 = System.currentTimeMillis() - start
            start = System.currentTimeMillis()
            val response3 = getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                model = Model.GIGA_CHAT_MAX
            )
            val time3 = System.currentTimeMillis() - start

            println("===== GigaChat =====")
            println(response1.choices.first().message.content)

            println("===== GigaChat-Pro =====")
            println(response2.choices.first().message.content)

            println("===== GigaChat-Max =====")
            println(response3.choices.first().message.content)
            val colWidth = 10
            val rowFormat = "| %-12s | %-${colWidth}s | %-${colWidth}s | %-${colWidth}s |"

            // Print Header
            println("-".repeat(50))
            println(String.format(rowFormat, "Model", "Time", "T in", "T out"))
            println("-".repeat(50))
            println(String.format(rowFormat, "GigaChat", time1, response1.usage.promptTokens, response1.usage.completionTokens))
            println(String.format(rowFormat, "GigaChat-Pro", time2, response2.usage.promptTokens, response2.usage.completionTokens))
            println(String.format(rowFormat, "GigaChat-Max", time3, response3.usage.promptTokens, response3.usage.completionTokens))
            println("-".repeat(50))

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
    model: Model = Model.GIGA_CHAT,
): Response {
    val systemMessage = if (systemRole != null) Message(Role.SYSTEM, systemRole) else null
    val messages = listOfNotNull(
        systemMessage,
        Message(Role.USER, prompt)
    )
    val chat = Chat(
        messages = messages,
        temperature = temperature,
        model = model,
    )
    val responseBody = client.post(REQUEST_URL) {
        contentType(ContentType.Application.Json)
        accept(ContentType.Application.Json)
        bearerAuth(token)
        setBody(json.encodeToString(chat))
    }.bodyAsText()
    val response = json.decodeFromString<Response>(responseBody)
    return response
}
