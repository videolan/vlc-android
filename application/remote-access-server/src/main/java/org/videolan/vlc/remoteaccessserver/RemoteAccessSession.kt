/*
 * ************************************************************************
 *  RemoteAccessSession.kt
 * *************************************************************************
 * Copyright © 2025 VLC authors and VideoLAN
 * Author: Nicolas POMEPUY
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston MA 02110-1301, USA.
 * **************************************************************************
 *
 *
 */

package org.videolan.vlc.remoteaccessserver

import android.content.SharedPreferences
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.Principal
import io.ktor.server.sessions.sessions
import org.videolan.tools.putSingle
import org.videolan.vlc.remoteaccessserver.ssl.SecretGenerator

private const val VALID_SESSIONS = "valid_sessions"

object RemoteAccessSession {
    // in seconds
    val maxAge = if (BuildConfig.DEBUG) 4 * 3600L else 3600L * 24L * 365L

    // in milliseconds. A session expiration is only refreshed once this delay has elapsed
    // since its last refresh, to avoid writing the sessions on every request
    private val refreshInterval = maxAge * 1000 / 100

    // Guards the read-modify-write of the stored sessions, as the requests are handled concurrently
    private val lock = Any()

    private val adapter: JsonAdapter<List<UserSession>> by lazy {
        Moshi.Builder().build().adapter(Types.newParameterizedType(MutableList::class.java, UserSession::class.java))
    }

    /**
     * Validate the session of a call and refresh its expiration if needed.
     * An unknown or expired session is cleared from the call.
     *
     * @param call the call to validate the session of
     * @param session the session sent by the client
     * @param settings the SharedPreferences to look into
     * @return the session if it's valid, null otherwise
     */
    fun validateSession(call: ApplicationCall, session: UserSession, settings: SharedPreferences): UserSession? {
        if (RemoteAccessServer.byPassAuth) return session
        var refreshed = false
        val validSession = synchronized(lock) {
            val sessions = getSessions(settings)
            sessions.firstOrNull { it.id == session.id }?.also {
                val newExpiration = System.currentTimeMillis() + maxAge * 1000
                if (newExpiration - it.maxAge >= refreshInterval) {
                    it.maxAge = newExpiration
                    saveSessions(settings, sessions)
                    refreshed = true
                }
            }
        }
        if (validSession == null) {
            call.sessions.clear("user_session")
            return null
        }
        if (refreshed) call.sessions.set("user_session", UserSession(id = validSession.id, validSession.maxAge))
        return validSession
    }

    /**
     * Get all the valid sessions and trim the expired ones if needed.
     * Must be called while holding [lock].
     *
     * @param settings the settings to retrieve the sessions
     * @return a list of valid sessions
     */
    private fun getSessions(settings: SharedPreferences): List<UserSession> {
        val sessionsString = settings.getString(VALID_SESSIONS, "[]") ?: "[]"
        val sessions = adapter.fromJson(sessionsString) ?: return listOf()
        val now = System.currentTimeMillis()
        val validSessions = sessions.filter { it.maxAge > now }
        if (validSessions.size != sessions.size) saveSessions(settings, validSessions)
        return validSessions
    }

    /**
     * Save the sessions. Must be called while holding [lock].
     */
    private fun saveSessions(settings: SharedPreferences, newList: List<UserSession>) {
        settings.putSingle(VALID_SESSIONS, adapter.toJson(newList))
    }


    /**
     * injects the cookie in the [call] headers
     *
     * @param call the call to inject the cookie into
     * @param settings the settings used to store the valid sessions
     */
    fun injectCookie(call: ApplicationCall, settings: SharedPreferences) {
        val id = SecretGenerator.generateRandomString()
        val value = UserSession(id = id, System.currentTimeMillis() + maxAge * 1000)
        synchronized(lock) {
            saveSessions(settings, getSessions(settings) + value)
        }
        call.sessions.set("user_session", value)
    }
}

data class UserSession(
        val id: String,
        var maxAge: Long
) : Principal
