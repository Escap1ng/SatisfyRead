package com.satisfyread.app.ui.toc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.Chapter
import com.satisfyread.app.domain.repository.BookRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class TocViewModel(
    bookRepository: BookRepository,
    private val bookId: Long,
) : ViewModel() {

    val chapters: StateFlow<List<Chapter>> = bookRepository.observeChapters(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val book: StateFlow<Book?> = flow { emit(bookRepository.getBook(bookId)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(container: AppContainer, bookId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { TocViewModel(container.bookRepository, bookId) }
        }
    }
}
