package io.github.andru1001.centi.data

import java.sql.Connection

/** Adaptador de sqlite-jdbc al contrato [MigrationDb]. */
class JdbcDb(val conn: Connection) : MigrationDb {
    override fun execSQL(sql: String, args: Array<Any?>) {
        conn.prepareStatement(sql).use { st ->
            args.forEachIndexed { i, v -> st.setObject(i + 1, v) }
            st.execute()
        }
    }

    override fun query(sql: String, args: Array<Any?>): List<List<Any?>> =
        conn.prepareStatement(sql).use { st ->
            args.forEachIndexed { i, v -> st.setObject(i + 1, v) }
            st.executeQuery().use { rs ->
                val n = rs.metaData.columnCount
                val out = mutableListOf<List<Any?>>()
                while (rs.next()) out += (1..n).map { rs.getObject(it) }
                out
            }
        }
}
