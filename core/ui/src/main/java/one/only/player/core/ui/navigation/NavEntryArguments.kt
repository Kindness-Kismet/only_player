package one.only.player.core.ui.navigation

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import java.io.Serializable

// Nav3 不向 SavedStateHandle 注入路由参数，这里按 Nav2 语义补齐
@Composable
fun ProvideNavEntryArguments(
    vararg arguments: Pair<String, Any?>,
    content: @Composable () -> Unit,
) {
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val argumentBundle = remember(arguments.toList()) { arguments.toBundle() }
    val argumentsOwner = remember(owner, argumentBundle) {
        ArgumentsViewModelStoreOwner(delegate = owner, arguments = argumentBundle)
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides argumentsOwner, content = content)
}

private fun Array<out Pair<String, Any?>>.toBundle(): Bundle = Bundle().apply {
    forEach { (name, value) ->
        when (value) {
            null -> Unit
            is String -> putString(name, value)
            is Long -> putLong(name, value)
            is Int -> putInt(name, value)
            is Boolean -> putBoolean(name, value)
            is Serializable -> putSerializable(name, value)
            else -> error("Unsupported navigation argument type: ${value::class.java.name}")
        }
    }
}

private class ArgumentsViewModelStoreOwner(
    private val delegate: ViewModelStoreOwner,
    private val arguments: Bundle,
) : ViewModelStoreOwner,
    HasDefaultViewModelProviderFactory {

    override val viewModelStore: ViewModelStore get() = delegate.viewModelStore

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = (delegate as HasDefaultViewModelProviderFactory).defaultViewModelProviderFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() {
            val delegateExtras = (delegate as HasDefaultViewModelProviderFactory).defaultViewModelCreationExtras
            return MutableCreationExtras().apply {
                delegateExtras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]?.let {
                    set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, it)
                }
                delegateExtras[SAVED_STATE_REGISTRY_OWNER_KEY]?.let {
                    set(SAVED_STATE_REGISTRY_OWNER_KEY, it)
                }
                delegateExtras[VIEW_MODEL_STORE_OWNER_KEY]?.let {
                    set(VIEW_MODEL_STORE_OWNER_KEY, it)
                }
                set(DEFAULT_ARGS_KEY, arguments)
            }
        }
}
