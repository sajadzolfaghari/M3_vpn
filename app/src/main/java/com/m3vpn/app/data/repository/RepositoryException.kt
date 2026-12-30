package com.m3vpn.app.data.repository

class RepositoryException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
