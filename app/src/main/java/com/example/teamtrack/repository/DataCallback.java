package com.example.teamtrack.repository;

/**
 * Generic asynchronous callback used across Firebase repositories.
 *
 * @param <T> expected result type on success
 */
public interface DataCallback<T> {
    void onSuccess(T result);

    void onError(String message);
}
