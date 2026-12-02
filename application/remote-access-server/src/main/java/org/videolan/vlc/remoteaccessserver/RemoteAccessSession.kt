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

    /**
     * Validate the session of a call and refresh its expiration.
     * An unknown or expired session is removed from the session storage.
     *
     * @param call the call to validate the session of
     * @param session the session sent by the client
     * @param settings the SharedPreferences to look into
     * @return the session if it's valid, null otherwise
     */
    fun validateSession(call: ApplicationCall, session: UserSession, settings: SharedPreferences): UserSession? {
        if (RemoteAccessServer.byPassAuth) return session
        val sessions = getSessions(settings)
        val validSession = sessions.firstOrNull { it.id == session.id }
        if (validSession == null) {
            call.sessions.clear("user_session")
            return null
        }
        validSession.maxAge = System.currentTimeMillis() + maxAge * 1000
        saveSessions(settings, sessions)
        call.sessions.set("user_session", UserSession(id = validSession.id, validSession.maxAge))
        return validSession
    }

    /**
     * Get all the valid sessions and trim the expired ones if needed
     *
     * @param settings the settings to retrieve the sessions
     * @return a list of valid sessions
     */
    private fun getSessions(settings: SharedPreferences): List<UserSession> {
        val sessionsString = settings.getString(VALID_SESSIONS, "[]") ?: "[]"
        val moshi: Moshi = Moshi.Builder().build()
        val type = Types.newParameterizedType(MutableList::class.java, UserSession::class.java)

        val adapter: JsonAdapter<List<UserSession>> = moshi.adapter(type)
        adapter.fromJson(sessionsString)?.let { sessions ->
            val validSessions = sessions.filter { it.maxAge > System.currentTimeMillis() }
            saveSessions(settings, validSessions)
            return validSessions
        }
        return listOf()
    }

    private fun saveSessions(settings: SharedPreferences, newList: List<UserSession>) {
        val moshi: Moshi = Moshi.Builder().build()
        val type = Types.newParameterizedType(MutableList::class.java, UserSession::class.java)
        val adapter: JsonAdapter<List<UserSession>> = moshi.adapter(type)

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
        val newList = getSessions(settings).toMutableList()
        newList.add(value)
        saveSessions(settings, newList.toList())
        call.sessions.set("user_session", value)
    }
}

data class UserSession(
        val id: String,
        var maxAge: Long
) : Principal
