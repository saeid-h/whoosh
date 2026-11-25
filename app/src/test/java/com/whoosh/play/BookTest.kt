package com.whoosh.play

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookTest {
    @Test
    fun picturesFillOneAfterAnother() {
        assertEquals(0f, Book.colour(0, 0), 0f)
        assertEquals(0.4f, Book.colour(0, 2), 0.001f)
        assertEquals(1f, Book.colour(0, 7), 0f)
        assertEquals(0.4f, Book.colour(1, 7), 0.001f)
        assertEquals(0f, Book.colour(2, 7), 0f)
        assertEquals(1, Book.current(7))
    }

    @Test
    fun finishingAPictureIsNoticedOnce() {
        assertNull(Book.finished(3, 4))
        assertEquals(0, Book.finished(3, 5))
        assertEquals(0, Book.finished(4, 7))
        assertNull(Book.finished(5, 7))
        assertEquals(1, Book.finished(9, 12))
    }

    @Test
    fun aFullBookStaysFull() {
        assertEquals(7, Book.finished(Book.STARS - 1, Book.STARS + 1))
        assertNull(Book.finished(Book.STARS, Book.STARS + 3))
        assertEquals(7, Book.current(500))
        assertEquals(1f, Book.colour(7, 500), 0f)
    }
}
