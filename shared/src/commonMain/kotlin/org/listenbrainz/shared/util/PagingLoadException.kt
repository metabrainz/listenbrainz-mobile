package org.listenbrainz.shared.util

import org.listenbrainz.shared.model.ResponseError

// LoadState.Error only holds a Throwable, so the ResponseError rides along inside one.
class PagingLoadException(val responseError: ResponseError?) : Exception(responseError?.toast)
