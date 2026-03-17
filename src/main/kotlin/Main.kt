import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.cert.X509Certificate
import java.util.*
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val AUTH_URL = "https://ngw.devices.sberbank.ru:9443/api/v2/oauth"
private const val REQUEST_URL = "https://gigachat.devices.sberbank.ru/api/v1/chat/completions"

val json = Json {ignoreUnknownKeys = true}

fun main() {

    val authKey = System.getenv("AUTH_KEY") ?: return

    print("Введите запрос: ")
    val prompt = readln()
    val requestID = UUID.randomUUID().toString()

    runBlocking {
        val client = createHttpClient()
        try {
            val authResponse: HttpResponse = client.post(AUTH_URL) {
                contentType(ContentType.Application.FormUrlEncoded)
                header(HttpHeaders.Accept, ContentType.Application.Json)
                header("RqUID", requestID)
                header(HttpHeaders.Authorization, "Basic $authKey")

                setBody(FormDataContent(parameters {
                    append("scope", "GIGACHAT_API_PERS")
                }))
            }

            if (authResponse.status != HttpStatusCode.OK) {
                println("Error: HTTP ${authResponse.status.value}")
                return@runBlocking
            }

            val responseBody = authResponse.bodyAsText()
            val jsonElement = json.parseToJsonElement(responseBody)

            val token = jsonElement.jsonObject["access_token"]?.jsonPrimitive?.content
                ?: return@runBlocking

            getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                systemRole = null,
                temperature = null,
                topP = null,
                maxTokens = null,
                repetitionPenalty = null,
            )

            getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                systemRole = "Ты - легкомысленный ребенок. Напиши ответ максимально применив фантазию, не выходя за программу средней школы.",
                temperature = 1.2f,
                topP = null,
                maxTokens = 200,
                repetitionPenalty = 0.9f
            )

            getChatResponse(
                client = client,
                token = token,
                prompt = prompt,
                systemRole = "Ты - профессор в университете. Напиши ответ емко, но без лишних деталей. Не более пяти предложений.",
                temperature = 0.7f,
                topP = 0.4f,
                maxTokens = 300,
                repetitionPenalty = 1.4f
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
    }
}

suspend fun getChatResponse(
    client: HttpClient,
    token: String,
    prompt: String,
    systemRole: String? = null,
    temperature: Float? = 1f,
    topP: Float? = 1f,
    maxTokens: Int? = null,
    repetitionPenalty: Float? = 1f,
) {
    val systemMessage = if (systemRole != null) Message(Role.SYSTEM, systemRole) else null
    val messages = listOfNotNull(
        systemMessage,
        Message(Role.USER, prompt)
    )
    val chat = Chat(
        messages = messages,
        temperature = temperature,
        topP = topP,
        maxTokens = maxTokens,
        repetitionPenalty = repetitionPenalty,
    )
    if (systemRole != null || temperature != null || topP != null || maxTokens != null || repetitionPenalty != null) {
        println("""===== RESTRICTED RESPONSE PARAMS =====
        |system role: $systemRole
        |temp: ${chat.temperature}
        |top_p: ${chat.topP}
        |max_tokens: ${chat.maxTokens}
        |repetition_penalty: ${chat.repetitionPenalty}
        |===== RESTRICTED RESPONSE =====
    """.trimMargin())
    } else println("===== DEFAULT RESPONSE =====")
    val responseBody = client.post(REQUEST_URL) {
        contentType(ContentType.Application.Json)
        accept(ContentType.Application.Json)
        bearerAuth(token)
        setBody(json.encodeToString(chat))
    }.bodyAsText()
    val response = json.decodeFromString<Response>(responseBody)
    println(response.choices.first().message.content)
    println("FINISH REASON: ${response.choices.first().finishReason}")
}
