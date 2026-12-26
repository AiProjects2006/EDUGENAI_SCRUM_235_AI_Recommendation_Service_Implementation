package com.ailearning.recommendationservice.exception;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationErrorResponse {

    private int status;
    private String error;
    private String message;
    private String path;
    private String timestamp;
    private Map<String, String> errors;
}
