package com.android.bingo.backend.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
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
                jdbcUrl = databaseUrl
                username = System.getenv("POSTGRES_USER") ?: System.getenv("DB_USER") ?: ""
                password = System.getenv("POSTGRES_PASSWORD") ?: System.getenv("DB_PASSWORD") ?: ""
                driverClassName = "org.postgresql.Driver"
            } else {
                jdbcUrl = "jdbc:h2:mem:bingodb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
                driverClassName = "org.h2.Driver"
                username = "sa"
                password = ""
            }
            maximumPoolSize = 10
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
