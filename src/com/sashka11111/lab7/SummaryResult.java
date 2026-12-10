package com.sashka11111.lab7;

sealed interface SummaryResult
        permits SummaryOk, SummaryFailure {
}

record SummaryOk(Summary summary) implements SummaryResult {
}

record SummaryFailure(ApiFailure failure) implements SummaryResult {
}
