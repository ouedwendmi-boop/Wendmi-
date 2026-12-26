package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.OperatorType
import com.example.data.model.SourceType
import com.example.data.model.SpaceType
import com.example.data.model.TransactionType
import com.example.data.model.ValidationStatus

class Converters {
    @TypeConverter
    fun fromOperator(value: OperatorType): String = value.name

    @TypeConverter
    fun toOperator(value: String): OperatorType =
        OperatorType.entries.find { it.name == value } ?: OperatorType.ORANGE_MONEY

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        TransactionType.entries.find { it.name == value } ?: TransactionType.MERCHANT_PAYMENT

    @TypeConverter
    fun fromSpaceType(value: SpaceType): String = value.name

    @TypeConverter
    fun toSpaceType(value: String): SpaceType =
        SpaceType.entries.find { it.name == value } ?: SpaceType.PROFESSIONAL

    @TypeConverter
    fun fromSourceType(value: SourceType): String = value.name

    @TypeConverter
    fun toSourceType(value: String): SourceType =
        SourceType.entries.find { it.name == value } ?: SourceType.MANUAL

    @TypeConverter
    fun fromValidationStatus(value: ValidationStatus): String = value.name

    @TypeConverter
    fun toValidationStatus(value: String): ValidationStatus =
        ValidationStatus.entries.find { it.name == value } ?: ValidationStatus.VALIDATED
}
