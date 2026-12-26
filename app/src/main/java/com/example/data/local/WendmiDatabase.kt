package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.OperatorType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class WendmiDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        private const val DB_NAME = "wendmi_money_track.db"

        @Volatile
        private var INSTANCE: WendmiDatabase? = null

        fun getInstance(context: Context): WendmiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): WendmiDatabase {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            lateinit var db: WendmiDatabase
            db = Room.databaseBuilder(context, WendmiDatabase::class.java, DB_NAME)
                .addCallback(object : Callback() {
                    override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                        super.onCreate(sqliteDb)
                        scope.launch {
                            db.accountDao().insertAllIgnore(defaultWallets())
                        }
                    }
                })
                .build()
            return db
        }

        fun defaultWallets(): List<AccountEntity> {
            val now = System.currentTimeMillis()
            return listOf(
                AccountEntity(
                    id = "acc_om_default",
                    operator = OperatorType.ORANGE_MONEY,
                    walletName = "Orange Money Principal",
                    maskedNumber = "**** 47 07",
                    initialBalanceFcfa = 0L,
                    createdAt = now,
                ),
                AccountEntity(
                    id = "acc_moov_default",
                    operator = OperatorType.MOOV_MONEY,
                    walletName = "Moov Money Principal",
                    maskedNumber = "**** 62 18",
                    initialBalanceFcfa = 0L,
                    createdAt = now + 1,
                ),
                AccountEntity(
                    id = "acc_telecel_default",
                    operator = OperatorType.TELECEL_MONEY,
                    walletName = "Telecel Money Principal",
                    maskedNumber = "**** 78 40",
                    initialBalanceFcfa = 0L,
                    createdAt = now + 2,
                ),
            )
        }
    }
}
