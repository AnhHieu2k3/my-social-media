package com.example.common.web;

import java.util.List;

/** One page of results. Pass {@code nextCursor} back to get the next page; null means no more. */
public record CursorPage<T>(List<T> items, String nextCursor) {
}
