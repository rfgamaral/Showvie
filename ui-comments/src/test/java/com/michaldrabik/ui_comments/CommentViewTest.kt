package com.michaldrabik.ui_comments

import android.content.Context
import android.view.View
import android.widget.TextView
import com.bumptech.glide.Glide
import com.michaldrabik.ui_base.common.RevealedSpoilers
import com.michaldrabik.ui_comments.databinding.ViewCommentBinding
import com.michaldrabik.ui_model.Comment
import com.michaldrabik.ui_model.User
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkClass
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.objenesis.ObjenesisStd

class CommentViewTest {

  private val taps = mutableMapOf<View, View.OnClickListener?>()
  private val texts = mutableMapOf<View, CharSequence?>()
  private val binding = ViewCommentBinding::class.java.declaredConstructors.single().run {
    isAccessible = true
    newInstance(*parameterTypes.mapIndexed(::createView).toTypedArray()) as ViewCommentBinding
  }
  private val row = spyk(ObjenesisStd().newInstance(CommentView::class.java)) {
    every { context } returns mockk<Context>(relaxed = true) {
      every { getString(R.string.textSpoilersWarning) } returns "Warning"
    }
  }

  @After
  fun tearDown() = unmockkAll()

  @Test
  fun `a revealed comment stays visible when its row is reused, and the others stay hidden`() {
    mockkStatic(Glide::class)
    every { Glide.with(any<View>()) } returns mockk(relaxed = true)
    setField("binding", binding)
    setField("colorTextPrimary\$delegate", lazyOf(0))
    setField("colorTextSecondary\$delegate", lazyOf(0))
    row.revealedSpoilers = RevealedSpoilers()
    val comment = createComment(id = 1, text = "He dies.")

    row.bind(comment, null)
    assertEquals("Warning", texts[binding.commentText])
    taps[binding.commentText]!!.onClick(binding.commentText)
    assertEquals("He dies.", texts[binding.commentText])

    row.bind(createComment(id = 2, text = "She leaves."), null)
    assertEquals("Warning", texts[binding.commentText])

    row.bind(comment.copy(isLoading = true), null)
    assertEquals("He dies.", texts[binding.commentText])
  }

  private fun createComment(
    id: Long,
    text: String,
  ) = Comment(
    id = id,
    parentId = 0,
    comment = text,
    userRating = 0F,
    spoiler = true,
    replies = 0,
    createdAt = null,
    updatedAt = null,
    user = User("", ""),
    isMe = false,
    isLoading = false,
    hasRepliesLoaded = false,
  )

  private fun setField(
    name: String,
    value: Any,
  ) = CommentView::class.java
    .getDeclaredField(name)
    .apply { isAccessible = true }
    .set(row, value)

  private fun createView(
    index: Int,
    type: Class<*>,
  ) = mockkClass(type.kotlin, relaxed = true).also { view ->
    view as View
    every { view.id } returns index
    every { view.setOnClickListener(any()) } answers { taps[view] = firstArg() }
    if (view is TextView) every { view.setText(any<CharSequence>()) } answers { texts[view] = firstArg() }
  }
}
