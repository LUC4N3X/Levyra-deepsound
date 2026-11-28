package timber.log

import org.slf4j.LoggerFactory

object Timber {
    private val logger = LoggerFactory.getLogger("Levyra")

    fun d(message: String, vararg args: Any?) = logger.debug(format(message, args))
    fun d(error: Throwable?, message: String, vararg args: Any?) = logger.debug(format(message, args), error)
    fun i(message: String, vararg args: Any?) = logger.info(format(message, args))
    fun w(message: String, vararg args: Any?) = logger.warn(format(message, args))
    fun w(error: Throwable?, message: String, vararg args: Any?) = logger.warn(format(message, args), error)
    fun w(error: Throwable?) = logger.warn("", error)
    fun e(message: String, vararg args: Any?) = logger.error(format(message, args))
    fun e(error: Throwable?, message: String, vararg args: Any?) = logger.error(format(message, args), error)

    private fun format(message: String, args: Array<out Any?>): String =
        if (args.isEmpty()) message else runCatching { message.format(*args) }.getOrDefault(message)
}
