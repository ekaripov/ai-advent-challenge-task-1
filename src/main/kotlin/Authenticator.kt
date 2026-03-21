
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.*

private const val AUTH_URL = "https://ngw.devices.sberbank.ru:9443/api/v2/oauth"

class Authenticator {
    private val authKey =
        System.getenv("AUTH_KEY") ?: throw Exception("AUTH_KEY env variable missing")

    suspend fun getToken(): String {
        val client = createHttpClient()
        val requestID = UUID.randomUUID().toString()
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
                throw Exception("Error: HTTP ${authResponse.status.value}")
            }

            val responseBody = authResponse.bodyAsText()
            val jsonElement = json.parseToJsonElement(responseBody)

            return jsonElement.jsonObject["access_token"]?.jsonPrimitive?.content
                ?: throw Exception("Token missing in response")
        }
        catch (e: Exception) {
            println(e.message)
            throw Exception("Authentication error: ${e.message}")
        }
        finally {
            client.close()
        }
    }
}
