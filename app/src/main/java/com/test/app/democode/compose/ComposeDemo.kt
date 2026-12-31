package com.test.app.democode.compose

import android.media.Image
import android.os.Message
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProduceStateScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.test.app.democode.LogUtils
import com.test.app.democode.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

class ComposeDemo {


    @Composable
    fun MoviesScreenWithKey(model: DemoViewModel) {
        val movies by model.moviesState.collectAsStateWithLifecycle()
        Column {
            for (movie in movies) {
                key(movie.id) {
                    MovieOverview(movie)
                }
            }
            for (movie in model.movies11.value) {
                key(movie.id) {
                    MovieOverview(movie)
                }
            }
        }
        Box {
            val listState = rememberLazyListState()

//            androidx.compose.foundation.Image(
//                modifier = Modifier.offset(
//                    with(LocalDensity.current) {
//                        // State read of firstVisibleItemScrollOffset in composition
//                        (listState.firstVisibleItemScrollOffset / 2).toDp()
//                    }
//                )
//            )

            LazyColumn(state = listState) {
                // ...
            }
        }
    }

    @Composable
    fun recycle(){
        Box {
            var imageHeightPx by remember { mutableIntStateOf(0) }

//            Image(
//                //painter = painterResource(R.drawable.rectangle),
//                contentDescription = "I'm above the text",
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .onSizeChanged { size ->
//                        // Don't do this
//                        imageHeightPx = size.height
//                    }
//            )

            BasicText(
                text = "I'm below the image",
                modifier = Modifier.padding(
                    top = with(LocalDensity.current) { imageHeightPx.toDp() }
                )
            )
        }
    }

    @Composable
    fun MovieOverview(x0: Movie) {
        // 函数体里的代码：在“组合阶段”执行
        LogUtils.d("ComposeDemo", "MovieOverview body, url=${x0.url}")
        val scope = rememberCoroutineScope()
        // SideEffect：在“组合成功应用到 UI 之后”执行
        SideEffect {
            LogUtils.d("ComposeDemo", "MovieOverview SideEffect, url=${x0.url}")
        }
        LaunchedEffect(Unit) { }
        BasicText(text = x0.url)

    }

    @Composable
    fun LandingScreen(onTimeout: () -> Unit) {

        // This will always refer to the latest onTimeout function that
        // LandingScreen was recomposed with
        val currentOnTimeout = rememberUpdatedState(onTimeout)
        val currentOnTimeout1 = remember{onTimeout}

        // Create an effect that matches the lifecycle of LandingScreen.
        // If LandingScreen recomposes, the delay shouldn't start again.
        LaunchedEffect(true) {
            delay(100)
            currentOnTimeout.value()


        }

        /* Landing screen content */
    }

    @Composable
    fun HomeScreen(
        lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
        onStart: () -> Unit, // Send the 'started' analytics event
        onStop: () -> Unit // Send the 'stopped' analytics event
    ) {
        // Safely update the current lambdas when a new one is provided
        val currentOnStart by rememberUpdatedState(onStart)
        val currentOnStop by rememberUpdatedState(onStop)

        // If `lifecycleOwner` changes, dispose and reset the effect
        DisposableEffect(lifecycleOwner) {
            // Create an observer that triggers our remembered callbacks
            // for sending analytics events
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    currentOnStart()
                } else if (event == Lifecycle.Event.ON_STOP) {
                    currentOnStop()
                }
            }

            // Add the observer to the lifecycle
            lifecycleOwner.lifecycle.addObserver(observer)

            // When the effect leaves the Composition, remove the observer
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        /* Home screen content */
    }

//    @Composable
//    fun loadNetworkImage(
//        url: String,
//        imageRepository: ImageRepository = ImageRepository()
//    ): State<Result<Image>> {
//        // Creates a State<T> with Result.Loading as initial value
//        // If either `url` or `imageRepository` changes, the running producer
//        // will cancel and will be re-launched with the new inputs.
//        return produceState<Result<Image>>(initialValue = 0, url, imageRepository) {
//            // In a coroutine, can make suspend calls
//            val image = imageRepository.load(url)
//
//            // Update State with either an Error or Success result.
//            // This will trigger a recomposition where this State is read
//            value = if (image == null) {
//                Result.Failure("Image request failed")
//            } else {
//                Result.Success(image)
//            }
//        }
//    }

    private fun produceState(
        initialValue: Int,
        key1: String,
        key2: ImageRepository,
        producer: suspend ProduceStateScope<Result<Image>>.() -> Unit
    ) {
    }

    @Composable
// When the messages parameter changes, the MessageList
// composable recomposes. derivedStateOf does not
// affect this recomposition.
    fun MessageList(messages: List<Message>) {
        Box {
            val listState = rememberLazyListState()

            val mutableState = remember { mutableStateOf("aaa") }
            var value by remember { mutableStateOf("aaa") }
            val (value1, setValue) = remember { mutableStateOf("aaa") }
            BasicText(text = value)
            LazyColumn(state = listState) {
                // ...
                mutableState.value = "bbb"
                value = "bbb"

            }

            // Show the button if the first visible item is past
            // the first item. We use a remembered derived state to
            // minimize unnecessary compositions
            val showButton by remember {
                derivedStateOf {
                    listState.firstVisibleItemIndex > 0
                }
            }
            LaunchedEffect(showButton) {
                if (showButton) {
                    LogUtils.d("Scroll", "离开顶部，index=") // 副作用
                }
            }
            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .map { index -> index > 0 }
                    .distinctUntilChanged()
                    .filter { it }
                    .collect {
                        //Todo
                    }
            }

            AnimatedVisibility(visible = showButton) {

            }
        }
    }

}

annotation class ImageRepository
