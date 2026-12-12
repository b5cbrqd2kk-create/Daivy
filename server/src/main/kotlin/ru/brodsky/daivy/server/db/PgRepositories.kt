package ru.brodsky.daivy.server.db

import ru.brodsky.daivy.server.model.BeatInput
import ru.brodsky.daivy.server.model.BeatRecord
import ru.brodsky.daivy.server.model.GenreRecord
import ru.brodsky.daivy.server.model.Role
import ru.brodsky.daivy.server.model.UserRecord
import java.sql.ResultSet
import java.sql.Types

// Реализации репозиториев на чистом JDBC (SQL-запросы с параметрами, без ORM).

private const val USER_COLUMNS =
    "u.id, u.login, u.display_name, u.password_hash, u.salt, u.role, " +
        "u.secret_question, u.secret_answer_hash, u.is_blocked, u.created_at"

private fun ResultSet.toUser() = UserRecord(
    id = getInt("id"),
    login = getString("login"),
    displayName = getString("display_name"),
    passwordHash = getString("password_hash"),
    salt = getString("salt"),
    role = Role.valueOf(getString("role")),
    secretQuestion = getString("secret_question"),
    secretAnswerHash = getString("secret_answer_hash"),
    isBlocked = getBoolean("is_blocked"),
    createdAt = getLong("created_at")
)

class PgUserRepository(private val db: Database) : UserRepository {

    override fun findById(id: Int): UserRecord? = db.use { c ->
        c.prepareStatement("SELECT $USER_COLUMNS FROM users u WHERE u.id = ?").use { st ->
            st.setInt(1, id)
            st.executeQuery().use { rs -> if (rs.next()) rs.toUser() else null }
        }
    }

    override fun findByLogin(login: String): UserRecord? = db.use { c ->
        c.prepareStatement("SELECT $USER_COLUMNS FROM users u WHERE lower(u.login) = lower(?)").use { st ->
            st.setString(1, login)
            st.executeQuery().use { rs -> if (rs.next()) rs.toUser() else null }
        }
    }

    override fun create(
        login: String, displayName: String, passwordHash: String, salt: String,
        role: Role, secretQuestion: String, secretAnswerHash: String
    ): UserRecord {
        val id = db.use { c ->
            c.prepareStatement(
                """INSERT INTO users (login, display_name, password_hash, salt, role,
                   secret_question, secret_answer_hash, created_at)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id"""
            ).use { st ->
                st.setString(1, login)
                st.setString(2, displayName)
                st.setString(3, passwordHash)
                st.setString(4, salt)
                st.setString(5, role.name)
                st.setString(6, secretQuestion)
                st.setString(7, secretAnswerHash)
                st.setLong(8, System.currentTimeMillis())
                st.executeQuery().use { rs -> rs.next(); rs.getInt(1) }
            }
        }
        return findById(id)!!
    }

    override fun updatePassword(id: Int, passwordHash: String, salt: String, secretAnswerHash: String) {
        db.use { c ->
            c.prepareStatement("UPDATE users SET password_hash = ?, salt = ?, secret_answer_hash = ? WHERE id = ?").use { st ->
                st.setString(1, passwordHash)
                st.setString(2, salt)
                st.setString(3, secretAnswerHash)
                st.setInt(4, id)
                st.executeUpdate()
            }
        }
    }

    override fun updateDisplayName(id: Int, displayName: String) {
        db.use { c ->
            c.prepareStatement("UPDATE users SET display_name = ? WHERE id = ?").use { st ->
                st.setString(1, displayName)
                st.setInt(2, id)
                st.executeUpdate()
            }
        }
    }

    override fun setBlocked(id: Int, blocked: Boolean) {
        db.use { c ->
            c.prepareStatement("UPDATE users SET is_blocked = ? WHERE id = ?").use { st ->
                st.setBoolean(1, blocked)
                st.setInt(2, id)
                st.executeUpdate()
            }
        }
    }

    override fun setRole(id: Int, role: Role) {
        db.use { c ->
            c.prepareStatement("UPDATE users SET role = ? WHERE id = ?").use { st ->
                st.setString(1, role.name)
                st.setInt(2, id)
                st.executeUpdate()
            }
        }
    }

    override fun findAll(): List<UserRecord> = db.use { c ->
        c.prepareStatement("SELECT $USER_COLUMNS FROM users u ORDER BY u.id").use { st ->
            st.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.toUser()) } }
        }
    }

    override fun createSession(userId: Int, token: String) {
        db.use { c ->
            c.prepareStatement("INSERT INTO sessions (token, user_id, created_at) VALUES (?, ?, ?)").use { st ->
                st.setString(1, token)
                st.setInt(2, userId)
                st.setLong(3, System.currentTimeMillis())
                st.executeUpdate()
            }
        }
    }

    override fun findBySessionToken(token: String): UserRecord? = db.use { c ->
        c.prepareStatement(
            "SELECT $USER_COLUMNS FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token = ?"
        ).use { st ->
            st.setString(1, token)
            st.executeQuery().use { rs -> if (rs.next()) rs.toUser() else null }
        }
    }

    override fun deleteSessionsOf(userId: Int) {
        db.use { c ->
            c.prepareStatement("DELETE FROM sessions WHERE user_id = ?").use { st ->
                st.setInt(1, userId)
                st.executeUpdate()
            }
        }
    }
}

class PgGenreRepository(private val db: Database) : GenreRepository {

    override fun findAll(): List<GenreRecord> = db.use { c ->
        c.prepareStatement("SELECT id, name FROM genres ORDER BY name").use { st ->
            st.executeQuery().use { rs ->
                buildList { while (rs.next()) add(GenreRecord(rs.getInt("id"), rs.getString("name"))) }
            }
        }
    }

    override fun findById(id: Int): GenreRecord? = db.use { c ->
        c.prepareStatement("SELECT id, name FROM genres WHERE id = ?").use { st ->
            st.setInt(1, id)
            st.executeQuery().use { rs -> if (rs.next()) GenreRecord(rs.getInt(1), rs.getString(2)) else null }
        }
    }

    override fun findByName(name: String): GenreRecord? = db.use { c ->
        c.prepareStatement("SELECT id, name FROM genres WHERE lower(name) = lower(?)").use { st ->
            st.setString(1, name)
            st.executeQuery().use { rs -> if (rs.next()) GenreRecord(rs.getInt(1), rs.getString(2)) else null }
        }
    }

    override fun create(name: String): GenreRecord = db.use { c ->
        c.prepareStatement("INSERT INTO genres (name) VALUES (?) RETURNING id, name").use { st ->
            st.setString(1, name)
            st.executeQuery().use { rs -> rs.next(); GenreRecord(rs.getInt(1), rs.getString(2)) }
        }
    }

    override fun delete(id: Int): Boolean = db.use { c ->
        c.prepareStatement("DELETE FROM genres WHERE id = ?").use { st ->
            st.setInt(1, id)
            st.executeUpdate() > 0
        }
    }
}

class PgBeatRepository(private val db: Database) : BeatRepository {

    private val select = """
        SELECT b.id, b.user_id, b.genre_id, g.name AS genre_name, b.title, b.bpm, b.swing,
               b.pattern, b.volumes, b.created_at, b.updated_at
        FROM beats b LEFT JOIN genres g ON g.id = b.genre_id
    """.trimIndent()

    private fun ResultSet.toBeat() = BeatRecord(
        id = getInt("id"),
        userId = getInt("user_id"),
        genreId = getInt("genre_id").takeIf { !wasNull() },
        genreName = getString("genre_name"),
        title = getString("title"),
        bpm = getInt("bpm"),
        swing = getInt("swing"),
        pattern = getString("pattern"),
        volumes = getString("volumes"),
        createdAt = getLong("created_at"),
        updatedAt = getLong("updated_at")
    )

    override fun findByUser(userId: Int): List<BeatRecord> = db.use { c ->
        c.prepareStatement("$select WHERE b.user_id = ? ORDER BY b.updated_at DESC").use { st ->
            st.setInt(1, userId)
            st.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.toBeat()) } }
        }
    }

    override fun findById(id: Int): BeatRecord? = db.use { c ->
        c.prepareStatement("$select WHERE b.id = ?").use { st ->
            st.setInt(1, id)
            st.executeQuery().use { rs -> if (rs.next()) rs.toBeat() else null }
        }
    }

    override fun create(userId: Int, input: BeatInput): BeatRecord {
        val now = System.currentTimeMillis()
        val id = db.use { c ->
            c.prepareStatement(
                """INSERT INTO beats (user_id, genre_id, title, bpm, swing, pattern, volumes, created_at, updated_at)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id"""
            ).use { st ->
                st.setInt(1, userId)
                if (input.genreId != null) st.setInt(2, input.genreId) else st.setNull(2, Types.INTEGER)
                st.setString(3, input.title)
                st.setInt(4, input.bpm)
                st.setInt(5, input.swing)
                st.setString(6, input.pattern)
                st.setString(7, input.volumes)
                st.setLong(8, now)
                st.setLong(9, now)
                st.executeQuery().use { rs -> rs.next(); rs.getInt(1) }
            }
        }
        return findById(id)!!
    }

    override fun update(id: Int, input: BeatInput): BeatRecord {
        db.use { c ->
            c.prepareStatement(
                """UPDATE beats SET genre_id = ?, title = ?, bpm = ?, swing = ?, pattern = ?, volumes = ?, updated_at = ?
                   WHERE id = ?"""
            ).use { st ->
                if (input.genreId != null) st.setInt(1, input.genreId) else st.setNull(1, Types.INTEGER)
                st.setString(2, input.title)
                st.setInt(3, input.bpm)
                st.setInt(4, input.swing)
                st.setString(5, input.pattern)
                st.setString(6, input.volumes)
                st.setLong(7, System.currentTimeMillis())
                st.setInt(8, id)
                st.executeUpdate()
            }
        }
        return findById(id)!!
    }

    override fun delete(id: Int): Boolean = db.use { c ->
        c.prepareStatement("DELETE FROM beats WHERE id = ?").use { st ->
            st.setInt(1, id)
            st.executeUpdate() > 0
        }
    }
}
