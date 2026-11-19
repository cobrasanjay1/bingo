package com.android.bingo.backend.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import java.net.URI
import java.sql.Connection
import javax.sql.DataSource

object DatabaseFactory {
    private var dataSource: DataSource? = null

    fun init() {
        if (dataSource != null) return

        val databaseUrl = System.getenv("DATABASE_URL")
            ?: System.getenv("POSTGRES_URL")
            ?: System.getenv("JDBC_DATABASE_URL")

        val config = HikariConfig().apply {
            if (!databaseUrl.isNullOrBlank()) {
                val (formattedUrl, user, pass) = parseDatabaseConfig(
                    databaseUrl,
                    System.getenv("POSTGRES_USER") ?: System.getenv("DB_USER"),
                    System.getenv("POSTGRES_PASSWORD") ?: System.getenv("DB_PASSWORD")
                )
                jdbcUrl = formattedUrl
                if (!user.isNullOrBlank()) username = user
                if (!pass.isNullOrBlank()) password = pass
                driverClassName = "org.postgresql.Driver"
            } else {
                jdbcUrl = "jdbc:h2:mem:bingodb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
                driverClassName = "org.h2.Driver"
                username = "sa"
                password = ""
            }
            maximumPoolSize = 10
            connectionTimeout = 10000
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_READ_COMMITTED"
        }

        dataSource = HikariDataSource(config)

        val flyway = Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()
        flyway.migrate()
    }

    private fun parseDatabaseConfig(
        rawUrl: String,
        envUser: String?,
        envPass: String?
    ): Triple<String, String?, String?> {
        val trimmed = rawUrl.trim()
        val cleanUrl = when {
            trimmed.startsWith("jdbc:") -> trimmed.removePrefix("jdbc:")
            else -> trimmed
        }

        return try {
            val uri = URI(cleanUrl)
            val host = uri.host ?: return Triple(rawUrl, envUser, envPass)
            val port = if (uri.port != -1) uri.port else 5432
            val path = uri.path.takeIf { !it.isNullOrBlank() } ?: "/postgres"
            val query = uri.query

            var user = envUser
            var pass = envPass

            if (uri.userInfo != null && uri.userInfo.contains(":")) {
                val parts = uri.userInfo.split(":", limit = 2)
                if (user.isNullOrBlank()) user = parts[0]
                if (pass.isNullOrBlank()) pass = parts[1]
            }

            val baseJdbcUrl = "jdbc:postgresql://$host:$port$path"
            val queryParams = if (!query.isNullOrBlank()) {
                if (query.contains("prepareThreshold")) query else "$query&prepareThreshold=0"
            } else {
                "prepareThreshold=0"
            }
            val finalJdbcUrl = "$baseJdbcUrl?$queryParams"

            Triple(finalJdbcUrl, user, pass)
        } catch (e: Exception) {
            Triple(rawUrl, envUser, envPass)
        }
    }

    fun <T> query(block: (Connection) -> T): T {
        val ds = dataSource ?: throw IllegalStateException("Database is not initialized")
        return ds.connection.use { conn ->
            try {
                val result = block(conn)
                conn.commit()
                result
            } catch (e: Exception) {
                conn.rollback()
                throw e
            }
        }
    }
}
