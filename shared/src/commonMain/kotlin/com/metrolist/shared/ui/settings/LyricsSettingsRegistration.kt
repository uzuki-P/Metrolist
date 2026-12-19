/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lyrics.AiProviderPresets
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.generated.resources.floating_lyrics_active_line_position
import com.metrolist.shared.generated.resources.floating_lyrics_active_line_zoom
import com.metrolist.shared.generated.resources.floating_lyrics_active_line_zoom_description
import com.metrolist.shared.generated.resources.floating_lyrics_animation
import com.metrolist.shared.generated.resources.floating_lyrics_line_spacing
import com.metrolist.shared.generated.resources.floating_lyrics_romanization_size
import com.metrolist.shared.generated.resources.floating_lyrics_text_outline
import com.metrolist.shared.generated.resources.floating_lyrics_text_outline_description
import com.metrolist.shared.generated.resources.floating_lyrics_translation_size
import com.metrolist.shared.generated.resources.floating_lyrics_word_animation
import com.metrolist.shared.generated.resources.floating_lyrics_word_animation_description
import com.metrolist.shared.generated.resources.floating_lyrics_word_animation_glow
import com.metrolist.shared.generated.resources.floating_lyrics_word_animation_lift
import com.metrolist.shared.generated.resources.floating_lyrics_word_animation_none
import com.metrolist.shared.generated.resources.floating_lyrics_word_animation_sweep
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.LyricsTextSizeRange
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_DEFAULT_ACTIVE_LINE_POSITION
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_DEFAULT_BACKGROUND_OPACITY
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_DEFAULT_LINE_SPACING_DP
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_DEFAULT_ROMANIZATION_SP
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_DEFAULT_TEXT_SP
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_DEFAULT_TRANSLATION_SP
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_LINE_SPACING_DP_RANGE
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_MAX_ACTIVE_LINE_POSITION
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_MIN_ACTIVE_LINE_POSITION
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_SUB_TEXT_SP_RANGE
import com.metrolist.shared.ui.components.lyrics.FLOATING_LYRICS_TEXT_SP_RANGE
import com.metrolist.shared.ui.components.lyrics.FloatingLyricsWordAnimation
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform
import kotlin.math.roundToInt

private fun isDirectLyricsTranslationProvider(provider: String): Boolean = provider == "DeepL (keyless)" || provider == "Google Translate"

@Composable
internal fun SettingsUiRegistryBuilder.registerLyricsSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val lyricsPositionChoices =
        listOf(
            SettingsChoice("LEFT", stringResource(Res.string.lyrics_text_position_left)),
            SettingsChoice("CENTER", stringResource(Res.string.lyrics_text_position_center)),
            SettingsChoice("RIGHT", stringResource(Res.string.lyrics_text_position_right)),
        )
    val lyricsAnimationChoices =
        listOf(
            SettingsChoice("Apple", stringResource(Res.string.apple_music_style)),
            SettingsChoice("Braccato", stringResource(Res.string.braccato_style)),
            SettingsChoice("Expressive", stringResource(Res.string.expressive_style)),
            SettingsChoice("Simple", stringResource(Res.string.simple_style)),
            SettingsChoice("None", stringResource(Res.string.none)),
        )
    page(
        id = SettingsPageId.LYRICS,
        title = stringResource(Res.string.lyrics_settings_title),
        subtitle = stringResource(Res.string.settings_lyrics_description),
        icon = MetrolistIcons.Outlined.Lyrics,
        tone = SettingsTone.ROSE,
    ) {
        group("alignment", stringResource(Res.string.lyrics_alignment)) {
            choice(
                id = "lyricsPosition",
                title = stringResource(Res.string.lyrics_alignment),
                valueLabel = lyricsPositionChoices.firstOrNull { it.id == settings.lyricsTextPosition.uppercase() }?.label,
                choices = lyricsPositionChoices,
                selectedChoiceId = settings.lyricsTextPosition.uppercase(),
            ) { settings.lyricsTextPosition = it }
            choice(
                id = "activeLyricsPosition",
                title = stringResource(Res.string.active_lyrics_alignment),
                valueLabel = lyricsPositionChoices.firstOrNull { it.id == settings.activeLyricsTextPosition.uppercase() }?.label,
                choices = lyricsPositionChoices,
                selectedChoiceId = settings.activeLyricsTextPosition.uppercase(),
            ) { settings.activeLyricsTextPosition = it }
            switch(
                id = "respectAgentPositioning",
                title = stringResource(Res.string.lyrics_respect_agent_positioning),
                description = stringResource(Res.string.lyrics_respect_agent_positioning_desc),
                checked = settings.respectAgentPositioning,
            ) { settings.respectAgentPositioning = it }
        }
        group("behavior", stringResource(Res.string.lyrics_behavior)) {
            switch(
                id = "preferWordSyncedLyrics",
                title = stringResource(Res.string.prefer_word_synced_lyrics),
                description = stringResource(Res.string.prefer_word_synced_lyrics_description),
                checked = settings.preferWordSyncedLyrics,
            ) { settings.preferWordSyncedLyrics = it }
            custom(
                id = "globalLyricsOffset",
                title = stringResource(Res.string.global_lyrics_offset),
                description = stringResource(Res.string.global_lyrics_offset_description),
            ) { onSettingValueChanged ->
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
                    LyricsOffsetEditor(
                        offsetMs = settings.globalLyricsOffsetMs,
                        onOffsetChange = {
                            settings.globalLyricsOffsetMs = it
                            onSettingValueChanged()
                        },
                        onDone = null,
                        title = stringResource(Res.string.global_lyrics_offset),
                    )
                    Text(
                        text = stringResource(Res.string.global_lyrics_offset_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            switch(
                id = "lyricsClickToSeek",
                title = stringResource(Res.string.lyrics_change_on_tap),
                description = stringResource(Res.string.lyrics_change_on_tap_desc),
                checked = settings.lyricsClickToSeek,
            ) { settings.lyricsClickToSeek = it }
            switch(
                id = "lyricsAutoScroll",
                title = stringResource(Res.string.lyrics_auto_scroll),
                description = stringResource(Res.string.lyrics_auto_scroll_desc),
                checked = settings.lyricsAutoScroll,
            ) { settings.lyricsAutoScroll = it }
            switch(
                id = "showLyricsOnPlayer",
                title = stringResource(Res.string.lyrics_show_on_player),
                description = stringResource(Res.string.lyrics_show_on_player_desc),
                checked = settings.showLyricsOnPlayer,
            ) { settings.showLyricsOnPlayer = it }
            // The desktop player has its own layout and does not place the line by this setting.
            if (host.platform != SettingsPlatform.DESKTOP) {
                switch(
                    id = "activeLyricsAboveArtwork",
                    title = stringResource(Res.string.lyrics_active_line_above_artwork),
                    description = stringResource(Res.string.lyrics_active_line_above_artwork_desc),
                    checked = settings.activeLyricsAboveArtwork,
                    enabled = settings.showLyricsOnPlayer,
                ) { settings.activeLyricsAboveArtwork = it }
            }
            switch(
                id = "hideStatusBar",
                title = stringResource(Res.string.lyrics_hide_status_bar_fullscreen),
                description = stringResource(Res.string.lyrics_hide_status_bar_fullscreen_desc),
                checked = settings.lyricsHideStatusBarInFullscreen,
            ) { settings.lyricsHideStatusBarInFullscreen = it }
        }
        group("display", stringResource(Res.string.lyrics_display)) {
            val colorChoices =
                listOf(
                    SettingsChoice("Theme", stringResource(Res.string.lyrics_color_follow_theme)),
                    SettingsChoice("Neutral", stringResource(Res.string.theme_palette_neutral)),
                )
            val colorChoice = if (settings.lyricsNeutralColor) "Neutral" else "Theme"
            choice(
                id = "lyricsColor",
                title = stringResource(Res.string.lyrics_text_color),
                valueLabel = colorChoices.first { it.id == colorChoice }.label,
                choices = colorChoices,
                selectedChoiceId = colorChoice,
            ) { settings.lyricsNeutralColor = it == "Neutral" }
            choice(
                id = "lyricsAnimation",
                title = stringResource(Res.string.lyrics_animation_style),
                valueLabel = lyricsAnimationChoices.firstOrNull { it.id == settings.lyricsAnimationStyle }?.label,
                choices = lyricsAnimationChoices,
                selectedChoiceId = settings.lyricsAnimationStyle,
            ) { settings.lyricsAnimationStyle = it }
            inlineSlider(
                id = "lyricsTextSize",
                title = stringResource(Res.string.lyrics_text_size),
                valueLabel = settings.lyricsTextSize.roundToInt().toString(),
                value = settings.lyricsTextSize,
                defaultValue = settings.defaultValue(settings::lyricsTextSize),
                range = LyricsTextSizeRange,
                steps = 29,
            ) { settings.lyricsTextSize = it.roundToInt().toFloat() }
            switch(
                id = "lyricsAlwaysShowBackgroundLines",
                title = stringResource(Res.string.lyrics_always_show_background_lines),
                description = stringResource(Res.string.lyrics_always_show_background_lines_description),
                checked = settings.lyricsAlwaysShowBackgroundLines,
            ) { settings.lyricsAlwaysShowBackgroundLines = it }
            inlineSlider(
                id = "lyricsLineSpacing",
                title = stringResource(Res.string.lyrics_line_spacing),
                valueLabel = "${(settings.lyricsLineSpacing * 10).roundToInt() / 10f}x",
                value = settings.lyricsLineSpacing,
                defaultValue = settings.defaultValue(settings::lyricsLineSpacing),
                range = 1f..2.5f,
                steps = 14,
            ) { settings.lyricsLineSpacing = (it * 10).roundToInt() / 10f }
            inlineSlider(
                id = "subtitleTextSize",
                title = stringResource(Res.string.subtitle_text_size),
                valueLabel = settings.subtitleTextSize.roundToInt().toString(),
                value = settings.subtitleTextSize,
                defaultValue = settings.defaultValue(settings::subtitleTextSize),
                range = 10f..40f,
                steps = 29,
            ) { settings.subtitleTextSize = it.roundToInt().toFloat() }
        }
        group("accessibility", stringResource(Res.string.lyrics_accessibility)) {
            switch(
                id = "lyricsActiveByRealTiming",
                title = stringResource(Res.string.lyrics_active_by_real_timing),
                description = stringResource(Res.string.lyrics_active_by_real_timing_description),
                checked = settings.lyricsActiveByRealTiming,
            ) { settings.lyricsActiveByRealTiming = it }
            switch(
                id = "lyricsProgressiveBlur",
                title = stringResource(Res.string.lyrics_progressive_blur),
                description = stringResource(Res.string.lyrics_progressive_blur_description),
                checked = settings.lyricsProgressiveBlur,
            ) { settings.lyricsProgressiveBlur = it }
            if (settings.playerBackgroundStyle == PlayerBackgroundStyle.LIQUID) {
                switch(
                    id = "lyricsPlusLighter",
                    title = stringResource(Res.string.lyrics_plus_lighter),
                    description = stringResource(Res.string.lyrics_plus_lighter_desc),
                    checked = settings.lyricsPlusLighter,
                ) { settings.lyricsPlusLighter = it }
            }
        }
        group("lyricsAdvanced", stringResource(Res.string.lyrics_settings_title)) {
            if (SettingsPageId.FLOATING_LYRICS in host.availablePages) {
                navigation(
                    "floatingLyrics",
                    stringResource(Res.string.floating_lyrics_title),
                    SettingsPageId.FLOATING_LYRICS,
                    description = stringResource(Res.string.floating_lyrics_description),
                )
            }
            if (SettingsPageId.LYRICS_SOURCES in host.availablePages) {
                navigation(
                    "sources",
                    stringResource(Res.string.lyrics_source_preference),
                    SettingsPageId.LYRICS_SOURCES,
                    description = stringResource(Res.string.settings_lyrics_sources_overview),
                )
            }
            if (SettingsPageId.LYRICS_AI_TRANSLATION in host.availablePages) {
                navigation(
                    "aiTranslation",
                    stringResource(Res.string.settings_ai_lyrics_translation),
                    SettingsPageId.LYRICS_AI_TRANSLATION,
                    description = stringResource(Res.string.settings_lyrics_translation_overview),
                )
            }
            if (SettingsPageId.LYRICS_ROMANIZATION in host.availablePages) {
                navigation(
                    "romanization",
                    stringResource(Res.string.lyrics_romanize_title),
                    SettingsPageId.LYRICS_ROMANIZATION,
                    description = stringResource(Res.string.settings_lyrics_romanization_overview),
                )
            }
        }
    }

    if (SettingsPageId.LYRICS_SOURCES in host.availablePages) {
        page(
            id = SettingsPageId.LYRICS_SOURCES,
            title = stringResource(Res.string.lyrics_source_preference),
            subtitle = stringResource(Res.string.settings_lyrics_sources_overview),
            icon = MetrolistIcons.Outlined.Lyrics,
            tone = SettingsTone.ROSE,
        ) {
            group(
                id = "providers",
                title = stringResource(Res.string.lyrics_source_preference),
                description = stringResource(Res.string.drag_to_reorder),
            ) {
                custom(
                    id = "providerOrder",
                    title = stringResource(Res.string.lyrics_source_preference),
                ) {
                    LyricsProviderOrderSetting()
                }
            }
            val scope = rememberCoroutineScope()
            val lyricsRepository = remember { KoinPlatform.getKoin().get<LyricsRepository>() }
            group("fetchedLyrics", stringResource(Res.string.fetched_lyrics)) {
                action(
                    id = "clearFetchedLyrics",
                    title = stringResource(Res.string.clear_fetched_lyrics),
                    description = stringResource(Res.string.clear_fetched_lyrics_description),
                    confirmationMessage = stringResource(Res.string.clear_fetched_lyrics_confirm),
                ) { scope.launch { lyricsRepository.clearFetchedLyrics() } }
            }
        }
    }

    if (SettingsPageId.LYRICS_AI_TRANSLATION in host.availablePages) {
        val preset = AiProviderPresets.find(settings.lyricsAiProvider) ?: AiProviderPresets.all.first()
        val provider = preset.id
        val directProvider = isDirectLyricsTranslationProvider(provider)
        val oauthConnected = preset.supportsOAuth && settings.lyricsOpenRouterOAuthKey.isNotBlank()
        val connectionTestState = rememberAiLyricsConnectionTestState(provider)
        val activationChoices =
            listOf(
                SettingsChoice("Automatic", stringResource(Res.string.automatic)),
                SettingsChoice("Manual", stringResource(Res.string.manual)),
            )
        val translationModeChoices =
            listOf(
                SettingsChoice("Literal", stringResource(Res.string.ai_translation_mode_literal)),
                SettingsChoice("Transcribed", stringResource(Res.string.ai_translation_mode_transcribed)),
            )
        val targetLanguageChoices = host.hostChoices[SettingsHostChoice.LYRICS_TARGET_LANGUAGE].orEmpty()
        val formalityChoices =
            listOf(
                SettingsChoice("default", stringResource(Res.string.ai_deepl_formality_default)),
                SettingsChoice("prefer_more", stringResource(Res.string.ai_deepl_formality_more)),
                SettingsChoice("prefer_less", stringResource(Res.string.ai_deepl_formality_less)),
            )
        customPage(
            id = SettingsPageId.LYRICS_AI_SETUP,
            title = stringResource(Res.string.ai_setup_title),
            subtitle = stringResource(Res.string.ai_setup_description),
            icon = MetrolistIcons.Outlined.Translate,
            tone = SettingsTone.ROSE,
        )
        page(
            id = SettingsPageId.LYRICS_AI_TRANSLATION,
            title = stringResource(Res.string.settings_ai_lyrics_translation),
            subtitle = stringResource(Res.string.settings_lyrics_translation_overview),
            icon = MetrolistIcons.Outlined.Translate,
            tone = SettingsTone.ROSE,
        ) {
            group("setup", stringResource(Res.string.ai_setup_title)) {
                navigation(
                    "aiSetup",
                    stringResource(Res.string.ai_setup_title),
                    SettingsPageId.LYRICS_AI_SETUP,
                    description = stringResource(Res.string.ai_setup_description),
                )
            }
            group("runtime", stringResource(Res.string.ai_runtime)) {
                switch(
                    id = "translationEnabled",
                    title = stringResource(Res.string.ai_translation_enable),
                    description = stringResource(Res.string.ai_translation_enable_description),
                    checked = settings.lyricsAiTranslationEnabled,
                ) { settings.lyricsAiTranslationEnabled = it }
                choice(
                    id = "activationMode",
                    title = stringResource(Res.string.ai_translation_trigger),
                    description =
                        stringResource(
                            if (settings.lyricsAiActivationMode == "Manual") {
                                Res.string.ai_translation_trigger_manual_description
                            } else {
                                Res.string.ai_translation_trigger_automatic_description
                            },
                        ),
                    valueLabel = activationChoices.firstOrNull { it.id == settings.lyricsAiActivationMode }?.label,
                    choices = activationChoices,
                    selectedChoiceId = settings.lyricsAiActivationMode,
                ) { settings.lyricsAiActivationMode = it }
                choice(
                    id = "translationMode",
                    title = stringResource(Res.string.mode),
                    valueLabel = translationModeChoices.firstOrNull { it.id == settings.lyricsAiTranslationMode }?.label,
                    choices = translationModeChoices,
                    selectedChoiceId = settings.lyricsAiTranslationMode,
                    enabled = !directProvider,
                    description = stringResource(Res.string.settings_translation_mode_summary),
                ) { settings.lyricsAiTranslationMode = it }
                if (targetLanguageChoices.isNotEmpty()) {
                    choice(
                        id = "targetLanguage",
                        title = stringResource(Res.string.ai_target_language),
                        valueLabel = targetLanguageChoices.firstOrNull { it.id == settings.lyricsAiTargetLanguage }?.label,
                        choices = targetLanguageChoices,
                        selectedChoiceId = settings.lyricsAiTargetLanguage,
                    ) { settings.lyricsAiTargetLanguage = it }
                    if (SettingsPageId.LYRICS_AI_SKIP_LANGUAGES in host.availablePages) {
                        navigation(
                            id = "skipLanguages",
                            title = stringResource(Res.string.ai_skip_languages),
                            destination = SettingsPageId.LYRICS_AI_SKIP_LANGUAGES,
                            description = stringResource(Res.string.ai_skip_languages_description),
                            valueLabel =
                                skippedLanguageChoices(targetLanguageChoices, settings.lyricsAiSkipLanguages)
                                    .joinToString { it.label }
                                    .ifEmpty { stringResource(Res.string.none) },
                        )
                    }
                }
            }
            group("provider", stringResource(Res.string.ai_provider)) {
                custom(
                    id = "provider",
                    title = stringResource(Res.string.ai_provider),
                    description = stringResource(Res.string.settings_translation_provider_summary),
                ) { onSettingValueChanged ->
                    AiProviderPicker(preset) { selected ->
                        settings.setLyricsAiApiKey(provider, settings.lyricsAiApiKeyFor(provider))
                        settings.lyricsAiProvider = selected.id
                        if (selected.id != "OpenRouter") settings.lyricsOpenRouterOAuthSession = ""
                        if (selected.endpoint.isNotBlank()) settings.lyricsAiBaseUrl = selected.endpoint
                        settings.lyricsAiModel = selected.defaultModel
                        if (isDirectLyricsTranslationProvider(selected.id)) settings.lyricsAiTranslationMode = "Literal"
                        onSettingValueChanged()
                    }
                }
            }
            if (!directProvider) {
                group("connection", stringResource(Res.string.ai_connection)) {
                    if (provider == "OpenRouter") {
                        custom(id = "openRouterSignIn", title = stringResource(Res.string.openrouter_sign_in_title)) {
                            OpenRouterAuthSetting()
                        }
                    }
                    val apiKey = if (provider == "DeepL") settings.lyricsDeepLApiKey else settings.lyricsAiApiKeyFor(provider)
                    text(
                        id = "apiKey",
                        title = stringResource(if (provider == "DeepL") Res.string.deepl_api_key else Res.string.ai_api_key_label),
                        description =
                            if (oauthConnected) {
                                stringResource(Res.string.ai_openrouter_oauth_active)
                            } else {
                                stringResource(
                                    when {
                                        apiKey.isNotBlank() -> Res.string.configured
                                        preset.keyless -> Res.string.ai_api_key_optional
                                        else -> Res.string.required
                                    },
                                )
                            },
                        value = apiKey,
                        enabled = !oauthConnected,
                        secret = true,
                    ) {
                        if (provider == "DeepL") {
                            settings.lyricsDeepLApiKey = it
                        } else {
                            settings.setLyricsAiApiKey(provider, it)
                        }
                    }
                    if (preset.editableEndpoint) {
                        text(
                            id = "baseUrl",
                            title = stringResource(Res.string.ai_base_url),
                            description = settings.lyricsAiBaseUrl,
                            value = settings.lyricsAiBaseUrl,
                            placeholder = preset.endpoint,
                        ) { settings.lyricsAiBaseUrl = it }
                    }
                    if (provider == "DeepL") {
                        choice(
                            id = "deepLFormality",
                            title = stringResource(Res.string.ai_deepl_formality),
                            valueLabel = formalityChoices.firstOrNull { it.id == settings.lyricsDeepLFormality }?.label,
                            choices = formalityChoices,
                            selectedChoiceId = settings.lyricsDeepLFormality,
                            description = stringResource(Res.string.settings_translation_formality_summary),
                        ) { settings.lyricsDeepLFormality = it }
                    }
                }
            }
            if (preset.isAi && !directProvider) {
                val apiKey = settings.lyricsAiApiKeyFor(provider)
                val modelsReady = oauthConnected || apiKey.isNotBlank() || preset.publicModelList || preset.keyless
                val (modelKey, modelUrl) = settings.lyricsAiCredentials(provider)
                val freeOnly = preset.keyless && modelKey.isBlank()
                group("models", stringResource(Res.string.ai_models)) {
                    custom(
                        id = "translationModel",
                        title = stringResource(Res.string.ai_translation_model),
                        enabled = modelsReady,
                        description = stringResource(Res.string.settings_translation_model_summary),
                    ) {
                        AiModelPicker(
                            title = stringResource(Res.string.ai_translation_model),
                            description = stringResource(Res.string.settings_translation_model_summary),
                            preset = preset,
                            model = settings.lyricsAiModel,
                            apiKey = modelKey,
                            baseUrl = modelUrl,
                            allowBlank = false,
                            freeOnly = freeOnly,
                            enabled = modelsReady,
                        ) { settings.lyricsAiModel = it }
                    }
                }
            }
            group(
                id = "prompt",
                title = stringResource(Res.string.ai_prompt),
                description = stringResource(Res.string.ai_prompt_line_count_description),
            ) {
                text(
                    id = "systemPrompt",
                    title = stringResource(Res.string.ai_system_prompt_label),
                    description =
                        stringResource(
                            if (settings.lyricsAiSystemPrompt.isBlank()) Res.string.ai_default_json_array_prompt else Res.string.configured,
                        ),
                    value = settings.lyricsAiSystemPrompt,
                    enabled =
                        preset.isAi && !directProvider &&
                            (
                                oauthConnected ||
                                    settings.lyricsAiApiKeyFor(provider).isNotBlank() ||
                                    preset.publicModelList ||
                                    preset.keyless
                            ),
                    multiline = true,
                ) { settings.lyricsAiSystemPrompt = it }
            }
            if (!directProvider) {
                group("connectionTest", stringResource(Res.string.ai_test_connection)) {
                    custom(id = "aiConnectionTest", title = stringResource(Res.string.ai_test_connection)) {
                        AiLyricsConnectionTestSetting(provider, oauthConnected, connectionTestState)
                    }
                }
            }
        }
    }

    if (SettingsPageId.FLOATING_LYRICS in host.availablePages) {
        page(
            id = SettingsPageId.FLOATING_LYRICS,
            title = stringResource(Res.string.floating_lyrics_title),
            subtitle = stringResource(Res.string.floating_lyrics_description),
            icon = MetrolistIcons.Outlined.Lyrics,
            tone = SettingsTone.ROSE,
        ) {
            val enabled = settings.floatingLyricsEnabled
            val percent = stringResource(Res.string.percent_symbol)
            group("floatingLyricsMaster", "") {
                mainSwitch(
                    id = "floatingLyricsEnabled",
                    title = stringResource(Res.string.floating_lyrics_enable),
                    checked = enabled,
                    description = stringResource(Res.string.floating_lyrics_description),
                ) { settings.floatingLyricsEnabled = it }
            }
            group("floatingLyricsWindow", stringResource(Res.string.floating_lyrics_window), enabled = enabled) {
                switch(
                    id = "floatingLyricsClickThrough",
                    title = stringResource(Res.string.floating_lyrics_click_through),
                    description =
                        stringResource(
                            if (host.platform == SettingsPlatform.DESKTOP) {
                                Res.string.floating_lyrics_click_through_description_desktop
                            } else {
                                Res.string.floating_lyrics_click_through_description
                            },
                        ),
                    checked = settings.floatingLyricsClickThrough,
                ) { settings.floatingLyricsClickThrough = it }
                switch(
                    id = "floatingLyricsHideWhenPaused",
                    title = stringResource(Res.string.floating_lyrics_hide_when_paused),
                    description = stringResource(Res.string.floating_lyrics_hide_when_paused_description),
                    checked = settings.floatingLyricsHideWhenPaused,
                ) { settings.floatingLyricsHideWhenPaused = it }
                if (host.platform == SettingsPlatform.DESKTOP) {
                    switch(
                        id = "floatingLyricsAutoHeight",
                        title = stringResource(Res.string.floating_lyrics_auto_height),
                        description = stringResource(Res.string.floating_lyrics_auto_height_description),
                        checked = settings.floatingLyricsAutoHeight,
                    ) { settings.floatingLyricsAutoHeight = it }
                    switch(
                        id = "floatingLyricsAlwaysShowControls",
                        title = stringResource(Res.string.floating_lyrics_always_show_controls),
                        description = stringResource(Res.string.floating_lyrics_always_show_controls_description),
                        checked = settings.floatingLyricsAlwaysShowControls,
                    ) { settings.floatingLyricsAlwaysShowControls = it }
                } else {
                    switch(
                        id = "floatingLyricsBarAtTop",
                        title = stringResource(Res.string.floating_lyrics_bar_at_top),
                        description = stringResource(Res.string.floating_lyrics_bar_at_top_description),
                        checked = settings.floatingLyricsBarAtTop,
                    ) { settings.floatingLyricsBarAtTop = it }
                }
                action(
                    id = "floatingLyricsReset",
                    title = stringResource(Res.string.floating_lyrics_reset),
                    description = stringResource(Res.string.floating_lyrics_reset_description),
                ) {
                    settings.floatingLyricsX = -1
                    settings.floatingLyricsY = -1
                    settings.floatingLyricsWidth = -1
                    settings.floatingLyricsHeight = -1
                }
            }
            group("floatingLyricsAppearance", stringResource(Res.string.appearance_title), enabled = enabled) {
                sizeSlider(
                    id = "floatingLyricsTextSize",
                    title = stringResource(Res.string.floating_lyrics_text_size),
                    value = settings.floatingLyricsTextSize,
                    defaultValue = FLOATING_LYRICS_DEFAULT_TEXT_SP,
                    range = FLOATING_LYRICS_TEXT_SP_RANGE,
                    enabled = enabled,
                ) { settings.floatingLyricsTextSize = it }
                sizeSlider(
                    id = "floatingLyricsRomanizationTextSize",
                    title = stringResource(Res.string.floating_lyrics_romanization_size),
                    value = settings.floatingLyricsRomanizationTextSize,
                    defaultValue = FLOATING_LYRICS_DEFAULT_ROMANIZATION_SP,
                    range = FLOATING_LYRICS_SUB_TEXT_SP_RANGE,
                    enabled = enabled,
                ) { settings.floatingLyricsRomanizationTextSize = it }
                sizeSlider(
                    id = "floatingLyricsTranslationTextSize",
                    title = stringResource(Res.string.floating_lyrics_translation_size),
                    value = settings.floatingLyricsTranslationTextSize,
                    defaultValue = FLOATING_LYRICS_DEFAULT_TRANSLATION_SP,
                    range = FLOATING_LYRICS_SUB_TEXT_SP_RANGE,
                    enabled = enabled,
                ) { settings.floatingLyricsTranslationTextSize = it }
                inlineSlider(
                    id = "floatingLyricsLineSpacing",
                    title = stringResource(Res.string.floating_lyrics_line_spacing),
                    valueLabel = "${settings.floatingLyricsLineSpacing}dp",
                    value = settings.floatingLyricsLineSpacing.toFloat(),
                    defaultValue = FLOATING_LYRICS_DEFAULT_LINE_SPACING_DP.toFloat(),
                    range = FLOATING_LYRICS_LINE_SPACING_DP_RANGE.first.toFloat()..FLOATING_LYRICS_LINE_SPACING_DP_RANGE.last.toFloat(),
                    steps = (FLOATING_LYRICS_LINE_SPACING_DP_RANGE.last - FLOATING_LYRICS_LINE_SPACING_DP_RANGE.first) / 2 - 1,
                    enabled = enabled,
                ) { settings.floatingLyricsLineSpacing = it.roundToInt() }
                inlineSlider(
                    id = "floatingLyricsActiveLinePosition",
                    title = stringResource(Res.string.floating_lyrics_active_line_position),
                    valueLabel = "${(settings.floatingLyricsActiveLinePosition * 100).roundToInt()}$percent",
                    value = settings.floatingLyricsActiveLinePosition,
                    defaultValue = FLOATING_LYRICS_DEFAULT_ACTIVE_LINE_POSITION,
                    range = FLOATING_LYRICS_MIN_ACTIVE_LINE_POSITION..FLOATING_LYRICS_MAX_ACTIVE_LINE_POSITION,
                    steps = 8,
                    enabled = enabled,
                ) { settings.floatingLyricsActiveLinePosition = it }
                switch(
                    id = "floatingLyricsTextOutline",
                    title = stringResource(Res.string.floating_lyrics_text_outline),
                    description = stringResource(Res.string.floating_lyrics_text_outline_description),
                    checked = settings.floatingLyricsTextOutline,
                ) { settings.floatingLyricsTextOutline = it }
                inlineSlider(
                    id = "floatingLyricsBackground",
                    title = stringResource(Res.string.floating_lyrics_background),
                    valueLabel = "${(settings.floatingLyricsBackgroundOpacity * 100).roundToInt()}$percent",
                    value = settings.floatingLyricsBackgroundOpacity,
                    defaultValue = FLOATING_LYRICS_DEFAULT_BACKGROUND_OPACITY,
                    range = 0f..1f,
                    steps = 19,
                    enabled = enabled,
                ) { settings.floatingLyricsBackgroundOpacity = it }
            }
            group("floatingLyricsAnimation", stringResource(Res.string.floating_lyrics_animation), enabled = enabled) {
                val wordAnimations =
                    listOf(
                        SettingsChoice(
                            FloatingLyricsWordAnimation.SWEEP.name,
                            stringResource(Res.string.floating_lyrics_word_animation_sweep),
                        ),
                        SettingsChoice(
                            FloatingLyricsWordAnimation.GLOW.name,
                            stringResource(Res.string.floating_lyrics_word_animation_glow),
                        ),
                        SettingsChoice(
                            FloatingLyricsWordAnimation.LIFT.name,
                            stringResource(Res.string.floating_lyrics_word_animation_lift),
                        ),
                        SettingsChoice(
                            FloatingLyricsWordAnimation.NONE.name,
                            stringResource(Res.string.floating_lyrics_word_animation_none),
                        ),
                    )
                val selectedWordAnimation = FloatingLyricsWordAnimation.from(settings.floatingLyricsWordAnimation).name
                choice(
                    id = "floatingLyricsWordAnimation",
                    title = stringResource(Res.string.floating_lyrics_word_animation),
                    description = stringResource(Res.string.floating_lyrics_word_animation_description),
                    valueLabel = wordAnimations.first { it.id == selectedWordAnimation }.label,
                    choices = wordAnimations,
                    selectedChoiceId = selectedWordAnimation,
                ) { settings.floatingLyricsWordAnimation = it }
                switch(
                    id = "floatingLyricsActiveLineZoom",
                    title = stringResource(Res.string.floating_lyrics_active_line_zoom),
                    description = stringResource(Res.string.floating_lyrics_active_line_zoom_description),
                    checked = settings.floatingLyricsActiveLineZoom,
                ) { settings.floatingLyricsActiveLineZoom = it }
            }
        }
    }

    val skipLanguageChoices =
        host.hostChoices[SettingsHostChoice.LYRICS_TARGET_LANGUAGE].orEmpty().filterNot { it.id == "device" }
    if (SettingsPageId.LYRICS_AI_SKIP_LANGUAGES in host.availablePages && skipLanguageChoices.isNotEmpty()) {
        val skipped =
            settings.lyricsAiSkipLanguages
                .split(',')
                .filter(String::isNotBlank)
                .toSet()
        page(
            id = SettingsPageId.LYRICS_AI_SKIP_LANGUAGES,
            title = stringResource(Res.string.ai_skip_languages),
            subtitle = stringResource(Res.string.ai_skip_languages_description),
            icon = MetrolistIcons.Outlined.Translate,
            tone = SettingsTone.ROSE,
        ) {
            group(
                id = "languages",
                title = stringResource(Res.string.languages),
                description = stringResource(Res.string.ai_skip_languages_requirement),
            ) {
                skipLanguageChoices.forEach { choice ->
                    switch(
                        id = "skipLanguage:${choice.id}",
                        title = choice.label,
                        checked = choice.id in skipped,
                    ) { enabled ->
                        settings.lyricsAiSkipLanguages =
                            skipLanguageChoices
                                .map { it.id }
                                .filter { if (it == choice.id) enabled else it in skipped }
                                .joinToString(",")
                    }
                }
            }
        }
    }

    if (SettingsPageId.LYRICS_ROMANIZATION in host.availablePages) {
        val romanizationLanguages = parseRomanizationLanguages(settings.lyricsRomanizeLanguages)
        page(
            id = SettingsPageId.LYRICS_ROMANIZATION,
            title = stringResource(Res.string.lyrics_romanize_title),
            subtitle = stringResource(Res.string.settings_lyrics_romanization_overview),
            icon = MetrolistIcons.Outlined.Translate,
            tone = SettingsTone.ROSE,
        ) {
            group("display", stringResource(Res.string.lyrics_romanization_display)) {
                val largerTextChoices =
                    listOf(
                        SettingsChoice("lyrics", stringResource(Res.string.lyrics)),
                        SettingsChoice("romanization", stringResource(Res.string.lyrics_romanize_title)),
                    )
                val romanizeAsMain = settings.isLyricsRomanizationActive && settings.lyricsRomanizeAsMain
                val largerTextChoiceId = if (romanizeAsMain) "romanization" else "lyrics"
                choice(
                    id = "romanizationLargerText",
                    title = stringResource(Res.string.lyrics_romanization_larger_text),
                    description = stringResource(Res.string.lyrics_romanization_larger_text_description),
                    valueLabel = largerTextChoices.first { it.id == largerTextChoiceId }.label,
                    choices = largerTextChoices,
                    selectedChoiceId = largerTextChoiceId,
                ) { selected ->
                    val useRomanization = selected == "romanization"
                    settings.lyricsRomanizeAsMain = useRomanization
                    if (useRomanization) {
                        settings.lyricsRomanizationEnabled = true
                    }
                }
                if (romanizeAsMain) {
                    switch(
                        id = "showSecondaryLyrics",
                        title = stringResource(Res.string.lyrics_romanization_show_original),
                        description = stringResource(Res.string.lyrics_romanization_show_original_description),
                        checked = settings.lyricsShowOriginalLyrics,
                    ) { settings.lyricsShowOriginalLyrics = it }
                } else {
                    switch(
                        id = "showSecondaryLyrics",
                        title = stringResource(Res.string.lyrics_romanization_show_romanization),
                        description = stringResource(Res.string.lyrics_romanization_show_romanization_description),
                        checked = settings.lyricsRomanizationEnabled,
                    ) { settings.lyricsRomanizationEnabled = it }
                }
                switch(
                    id = "syllableRomanization",
                    title = stringResource(Res.string.lyrics_romanization_syllable_title),
                    description = stringResource(Res.string.lyrics_romanization_syllable_description),
                    checked = settings.lyricsSyllableRomanizationEnabled,
                ) { settings.lyricsSyllableRomanizationEnabled = it }
                switch(
                    id = "cyrillicPerLine",
                    title = stringResource(Res.string.lyrics_romanization_detect_cyrillic_per_line),
                    description = stringResource(Res.string.lyrics_romanization_detect_cyrillic_per_line_description),
                    checked = settings.lyricsRomanizeCyrillicByLine,
                ) { settings.lyricsRomanizeCyrillicByLine = it }
            }
            group(
                id = "languages",
                title = stringResource(Res.string.languages),
                description = stringResource(Res.string.lyrics_romanization_languages_description),
            ) {
                romanizationLanguages.forEach { (language, checked) ->
                    switch(
                        id = "romanize:$language",
                        title = romanizationLanguageLabel(language),
                        checked = checked,
                    ) { enabled ->
                        settings.lyricsRomanizeLanguages =
                            romanizationLanguages
                                .toMutableMap()
                                .apply { this[language] = enabled }
                                .entries
                                .joinToString(",") { (name, selected) -> "$name:$selected" }
                    }
                }
            }
        }
    }
}

private fun skippedLanguageChoices(
    choices: List<SettingsChoice>,
    value: String,
): List<SettingsChoice> {
    val skipped = value.split(',').filter(String::isNotBlank).toSet()
    return choices.filter { it.id != "device" && it.id in skipped }
}

private fun SettingsGroupRegistryBuilder.sizeSlider(
    id: String,
    title: String,
    value: Int,
    defaultValue: Int,
    range: IntRange,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
) {
    inlineSlider(
        id = id,
        title = title,
        valueLabel = "${value}sp",
        value = value.toFloat(),
        defaultValue = defaultValue.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1,
        enabled = enabled,
    ) { onValueChange(it.roundToInt()) }
}
