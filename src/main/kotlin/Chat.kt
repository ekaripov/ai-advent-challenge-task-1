import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Chat(
    @Required
    val messages: List<Message>,
    @Required
    val model: Model = Model.GIGA_CHAT,
    val temperature: Float? = null,
    @SerialName("top_p")
    val topP: Float? = null,
    val stream: Boolean = false,
    @SerialName("max_tokens")
    val maxTokens: Int? = null,
    @SerialName("repetition_penalty")
    val repetitionPenalty: Float? = null,
)

@Serializable
data class Message(
    val role: Role,
    val content: String,
)

@Serializable
enum class Model {
    @SerialName("GigaChat-2")
    GIGA_CHAT,
    @SerialName("GigaChat-2-Pro")
    GIGA_CHAT_PRO,
    @SerialName("GigaChat-2-Max")
    GIGA_CHAT_MAX,
}

@Serializable
enum class Role(val value: String) {
    @SerialName("system")
    SYSTEM("system"),
    @SerialName("user")
    USER("user"),
    @SerialName("assistant")
    ASSISTANT("assistant"),
    @SerialName("function")
    FUNCTION("function"),
}

@Serializable
data class Response(
    val choices: List<Choice>,
    val usage: Usage,
)
@Serializable
data class Choice(
    val message: Message,
    val index: Int,
    @SerialName("finish_reason")
    val finishReason: FinishReason,
)

@Serializable
enum class FinishReason(val value: String) {
    @SerialName("stop")
    STOP("stop"),
    @SerialName("length")
    LENGTH("length"),
    @SerialName("blacklist")
    BLACKLIST("blacklist"),
    @SerialName("error")
    ERROR("error"),
}

@Serializable
data class Usage(
    @SerialName("prompt_tokens")
    val promptTokens: Int,
    @SerialName("completion_tokens")
    val completionTokens: Int,
    @SerialName("total_tokens")
    val totalTokens: Int,
    @SerialName("precached_prompt_tokens")
    val precachedPromptTokens: Int,
)

