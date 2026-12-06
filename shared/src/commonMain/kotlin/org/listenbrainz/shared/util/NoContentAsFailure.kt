package org.listenbrainz.shared.util

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.HttpResponsePipeline
import io.ktor.http.HttpStatusCode

class NoContentException : Exception()

// Parsing an empty 204 fails without its status, so callers couldn't tell it apart from a broken response.
val NoContentAsFailure = createClientPlugin("NoContentAsFailure") {
    client.responsePipeline.intercept(HttpResponsePipeline.Receive) { (info, _) ->
        val expectsBody = info.type != Unit::class
        if (context.response.status == HttpStatusCode.NoContent && expectsBody) {
            throw NoContentException()
        }
    }
}
