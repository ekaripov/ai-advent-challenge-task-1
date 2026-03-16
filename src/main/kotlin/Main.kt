import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import java.util.UUID
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val AUTH_URL = "https://ngw.devices.sberbank.ru:9443/api/v2/oauth"
private const val REQUEST_URL = "https://gigachat.devices.sberbank.ru/api/v1/chat/completions"

fun main() {

    print("Введите запрос: ")
    val prompt = readln()
    val authKey = System.getenv("AUTH_KEY")
    val requestID = UUID.randomUUID().toString()

    val promptJson = """
        {
          "model": "GigaChat",
          "messages": [
            {
              "role": "user",
              "content": "$prompt"
            }
          ],
          "stream": false,
          "repetition_penalty": 1
        }
    """.trimIndent()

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
            val json = Json { ignoreUnknownKeys = true }
            val jsonElement = json.parseToJsonElement(responseBody)

            val token = jsonElement.jsonObject["access_token"]?.jsonPrimitive?.content
                ?: return@runBlocking
            val mainResponse = client.post(REQUEST_URL) {
                contentType(ContentType.Application.Json)
                accept(ContentType.Application.Json)
                bearerAuth(token)
                setBody(promptJson)
            }
            val responseElement = json.parseToJsonElement(mainResponse.bodyAsText())
            println(responseElement.jsonObject["choices"]?.jsonArray[0]?.jsonObject["message"]?.jsonObject["content"]?.jsonPrimitive?.content)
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
        override fun checkClientTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = arrayOf()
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


