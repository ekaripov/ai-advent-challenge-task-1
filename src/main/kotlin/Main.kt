import io.ktor.client.*
import io.ktor.client.engine.cio.*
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
    val prompt = "У нас есть 3 ведра разного максимального объема: 3 литра, 7 литров, 20 литров. Нельзя наполнять ведра больше максимального объема. Необходимо сделать так, чтобы в одном любом ведре было ровно 5 литров. Возможные действия: 1. Наполнить ведро 2. Вылить все из ведра 3. Перелить из меньшего ведра в большее все содержимое 4. Перелить из большего ведра в меньшее до наполнения меньшего."
    println("Изначальный вопрос: $prompt")
    val authenticator = Authenticator()

    runBlocking {
        val client = createHttpClient()
        try {
            val token = authenticator.getToken()

            println("===== Default =====")
            println(
                getChatResponse(
                    client = client,
                    token = token,
                    prompt = prompt,
                    systemRole = "используй в ответе только текст, без разметки"
                )
            )

            println("===== Пошагово =====")
            println(getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                systemRole = "Решай пошагово. используй в ответе только текст, без разметки",
            ))

            println("===== Prompt =====")
            val aiPrompt = getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                systemRole = "Составь запрос для решения задачи с помощью нейросети. используй в ответе только текст, без разметки",
            )
            println("Сгенерированный запрос: $aiPrompt")
            println("Ответ на запрос: " + getChatResponse(
                client = client,
                token = token,
                prompt = aiPrompt,
                systemRole = "используй в ответе только текст, без разметки"
            ))
            println("===== Группа экспертов =====")
            println(getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                systemRole = "Представь, что задачу решает группа экспертов, состоящая из математика, инженера и любителя головоломок. Приведи решение задачи от каждого из них. используй в ответе только текст, без разметки"
            ))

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
    }
}

suspend fun getChatResponse(
    client: HttpClient,
    token: String,
    prompt: String,
    systemRole: String? = null,
): String {
    val systemMessage = if (systemRole != null) Message(Role.SYSTEM, systemRole) else null
    val messages = listOfNotNull(
        systemMessage,
        Message(Role.USER, prompt)
    )
    val chat = Chat(
        messages = messages,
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
