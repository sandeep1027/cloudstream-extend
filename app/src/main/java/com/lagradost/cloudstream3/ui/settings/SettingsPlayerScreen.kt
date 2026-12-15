package com.lagradost.cloudstream3.ui.settings

import android.text.format.Formatter.formatShortFileSize
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.lagradost.cloudstream3.CommonActivity.activity
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.actions.VideoClickActionHolder
import com.lagradost.cloudstream3.torrin.DebridLogger
import com.lagradost.cloudstream3.torrin.RealDebrid
import com.lagradost.cloudstream3.torrin.TorBox
import com.lagradost.cloudstream3.torrin.Torrin
import com.lagradost.cloudstream3.ui.player.source_priority.QualityProfileDialog
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.getFolderSize
import com.lagradost.cloudstream3.ui.subtitles.ChromecastSubtitlesFragment
import com.lagradost.cloudstream3.ui.subtitles.SubtitlesFragment
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.videoskip.SkipType
import com.lagradost.cloudstream3.utils.videoskip.res
import com.lagradost.cloudstream4.SoftwareDecoding
import com.lagradost.cloudstream4.compose.EMULATOR
import com.lagradost.cloudstream4.compose.PHONE
import com.lagradost.cloudstream4.compose.TV
import com.lagradost.cloudstream4.compose.isLayout
import com.lagradost.cloudstream4.rememberAppSettings
import com.mihon.presentation.settings.Preference
import com.mihon.presentation.settings.SearchableSettings
import com.mihon.presentation.settings.collectAsState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.reflect.jvm.jvmName

object SettingsPlayerScreen : SearchableSettings {
    @Composable
    override fun getTitleRes(): String = stringResource(R.string.category_player)

    @Composable
    override fun getPreferences(): List<Preference> {
        val settings = rememberAppSettings()

        val context = LocalContext.current
        val defaultPlayerName = stringResource(R.string.player_settings_play_in_app)
        val players = remember(context) {
            mapOf("" to defaultPlayerName) + VideoClickActionHolder.getPlayers()
                .associate { player ->
                    player.uniqueId() to (player.name.asStringNull(context)
                        ?: player::class.simpleName ?: player::class.jvmName)
                }
        }

        var cacheSize by remember { mutableLongStateOf(0L) }
        var cacheCleared by remember { mutableIntStateOf(0) }
        val cacheDir = LocalContext.current.cacheDir
        LaunchedEffect(cacheCleared) {
            withContext(Dispatchers.IO) {
                cacheSize = getFolderSize(cacheDir)
            }
        }

        val autoSkipEnabled by settings.player.autoSkipEnabled.collectAsState()

        return persistentListOf(
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_subtitles),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.player_subtitles_settings),
                        subtitle = stringResource(R.string.player_subtitles_settings_des),
                        icon = painterResource(R.drawable.subtitles_gear_24px),
                        onClick = {
                            SubtitlesFragment.push(activity, false)
                        }),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.chromecast_subtitles_settings),
                        subtitle = stringResource(R.string.chromecast_subtitles_settings_des),
                        icon = painterResource(R.drawable.cast),
                        onClick = {
                            ChromecastSubtitlesFragment.push(activity, false)
                        }),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_torrent),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.debrid_optional_title),
                        subtitle = stringResource(R.string.debrid_optional_des),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.debrid.localTorrentPrimary,
                        title = stringResource(R.string.local_torrent_primary),
                        subtitle = stringResource(R.string.local_torrent_primary_des),
                        icon = painterResource(R.drawable.dns_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.debrid.autoAcceptTorrent,
                        title = stringResource(R.string.auto_accept_torrent),
                        subtitle = stringResource(R.string.auto_accept_torrent_des),
                        icon = painterResource(R.drawable.ic_baseline_check_24),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.debrid.torrentPrebufferMb,
                        title = stringResource(R.string.torrent_prebuffer),
                        subtitle = stringResource(R.string.torrent_prebuffer_des),
                        valueRange = 5..50,
                        steps = 9,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_debrid),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.debrid.torrinEnabled,
                        title = stringResource(R.string.torrin_enabled),
                        subtitle = stringResource(R.string.torrin_enabled_des),
                        icon = painterResource(R.drawable.dns_24px),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.debrid.torrinApiKey,
                        title = stringResource(R.string.torrin_api_key),
                        subtitle = stringResource(R.string.torrin_api_key_des),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.debrid.torrinBaseUrl,
                        title = stringResource(R.string.torrin_base_url),
                        subtitle = stringResource(R.string.torrin_base_url_des),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.debrid.torrinTimeoutSeconds,
                        title = stringResource(R.string.debrid_timeout),
                        subtitle = stringResource(R.string.debrid_timeout_des),
                        valueRange = 30..600,
                        steps = 56,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Test Torrin Connection",
                        subtitle = "Verify your Torrin API key",
                        icon = painterResource(R.drawable.dns_24px),
                        onClick = {
                            ioSafe {
                                val (success, message) = Torrin.testConnection(context)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.debrid.torboxEnabled,
                        title = stringResource(R.string.torbox_enabled),
                        subtitle = stringResource(R.string.torbox_enabled_des),
                        icon = painterResource(R.drawable.dns_24px),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.debrid.torboxApiKey,
                        title = stringResource(R.string.torbox_api_key),
                        subtitle = stringResource(R.string.torbox_api_key_des),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.debrid.torboxTimeoutSeconds,
                        title = stringResource(R.string.debrid_timeout),
                        subtitle = stringResource(R.string.debrid_timeout_des),
                        valueRange = 30..600,
                        steps = 56,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Test TorBox Connection",
                        subtitle = "Verify your TorBox API key and show account info",
                        icon = painterResource(R.drawable.dns_24px),
                        onClick = {
                            ioSafe {
                                val (success, message) = TorBox.testConnection(context)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.debrid.realDebridEnabled,
                        title = "Real-Debrid",
                        subtitle = "Enable Real-Debrid debrid service",
                        icon = painterResource(R.drawable.dns_24px),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.debrid.realDebridApiKey,
                        title = "Real-Debrid API Key",
                        subtitle = "Your Real-Debrid API token",
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.debrid.realDebridTimeoutSeconds,
                        title = stringResource(R.string.debrid_timeout),
                        subtitle = stringResource(R.string.debrid_timeout_des),
                        valueRange = 30..600,
                        steps = 56,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Test Real-Debrid Connection",
                        subtitle = "Verify your Real-Debrid API key and show account info",
                        icon = painterResource(R.drawable.dns_24px),
                        onClick = {
                            ioSafe {
                                val (success, message) = RealDebrid.testConnection(context)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.debrid.debridDebugEnabled,
                        title = "Debug Logging",
                        subtitle = "Enable verbose logging for debrid services (check Logcat)",
                        icon = painterResource(R.drawable.build_24px),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.prowlarr_category),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.provider.prowlarrHost,
                        title = stringResource(R.string.prowlarr_host),
                        subtitle = stringResource(R.string.prowlarr_host_des),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.provider.prowlarrApiKey,
                        title = stringResource(R.string.prowlarr_api_key),
                        subtitle = stringResource(R.string.prowlarr_api_key_des),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_metadata),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.provider.tmdbApiKey,
                        title = stringResource(R.string.tmdb_api_key),
                        subtitle = stringResource(R.string.tmdb_api_key_des),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.tmdbRegion,
                        title = stringResource(R.string.tmdb_region),
                        subtitle = stringResource(R.string.tmdb_region_des),
                        entries = mapOf(
                            "US" to "United States",
                            "IN" to "India",
                            "GB" to "United Kingdom",
                            "CA" to "Canada",
                            "AU" to "Australia",
                            "DE" to "Germany",
                            "FR" to "France",
                            "ES" to "Spain",
                            "IT" to "Italy",
                            "JP" to "Japan",
                            "KR" to "South Korea",
                            "BR" to "Brazil",
                            "MX" to "Mexico",
                            "RU" to "Russia",
                            "CN" to "China",
                        ),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.tmdbLanguage,
                        title = stringResource(R.string.tmdb_language),
                        subtitle = stringResource(R.string.tmdb_language_des),
                        entries = mapOf(
                            "en-US" to "English (US)",
                            "en-GB" to "English (UK)",
                            "hi-IN" to "Hindi",
                            "ta-IN" to "Tamil",
                            "te-IN" to "Telugu",
                            "ml-IN" to "Malayalam",
                            "kn-IN" to "Kannada",
                            "mr-IN" to "Marathi",
                            "gu-IN" to "Gujarati",
                            "bn-IN" to "Bengali",
                            "pa-IN" to "Punjabi",
                            "ur-IN" to "Urdu",
                            "es-ES" to "Spanish",
                            "fr-FR" to "French",
                            "de-DE" to "German",
                            "it-IT" to "Italian",
                            "pt-BR" to "Portuguese (Brazil)",
                            "ru-RU" to "Russian",
                            "ja-JP" to "Japanese",
                            "ko-KR" to "Korean",
                            "zh-CN" to "Chinese (Simplified)",
                        ),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.provider.mdblistApiKey,
                        title = stringResource(R.string.mdblist_api_key),
                        subtitle = stringResource(R.string.mdblist_api_key_des),
                    ),
                    Preference.PreferenceItem.EditTextPreference(
                        preference = settings.provider.traktApiKey,
                        title = stringResource(R.string.trakt_api_key),
                        subtitle = stringResource(R.string.trakt_api_key_des),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_player_features),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.ListPreference(
                        title = stringResource(R.string.player_pref),
                        icon = painterResource(R.drawable.play_arrow_24px),
                        preference = settings.player.defaultPlayer,
                        entries = players,
                    ),

                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.source_priority),
                        subtitle = stringResource(R.string.source_priority_help),
                        icon = painterResource(R.drawable.ic_baseline_people_24),
                        onClick = {
                            ioSafe {
                                val defaultSources = QualityProfileDialog.getAllDefaultSources()
                                val activity = activity ?: return@ioSafe
                                activity.runOnUiThread {
                                    QualityProfileDialog(
                                        activity,
                                        R.style.DialogFullscreenPlayer,
                                        defaultSources,
                                    ).show()
                                }
                            }
                        }),

                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.pipEnabled,
                        title = stringResource(R.string.picture_in_picture),
                        subtitle = stringResource(R.string.picture_in_picture_des),
                        icon = painterResource(R.drawable.pip_24px),
                    ),

                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.resizeEnabled,
                        title = stringResource(R.string.player_size_settings),
                        subtitle = stringResource(R.string.player_size_settings_des),
                        icon = painterResource(R.drawable.aspect_ratio_24px),
                    ),

                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.speedEnabled,
                        title = stringResource(R.string.eigengraumode_settings),
                        subtitle = stringResource(R.string.speed_setting_summary),
                        icon = painterResource(R.drawable.ic_baseline_speed_24),
                    ),

                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.compressorEnabled,
                        title = stringResource(R.string.compressor_setting),
                        subtitle = stringResource(R.string.compressor_setting_summary),
                        icon = painterResource(R.drawable.ic_compressor_24),
                    ),

                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.tiktokEnabled,
                        title = stringResource(R.string.speedup_title),
                        subtitle = stringResource(R.string.speedup_summary),
                        icon = painterResource(R.drawable.speedup),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.autoPlayEnabled,
                        title = stringResource(R.string.autoplay_next_settings),
                        subtitle = stringResource(R.string.autoplay_next_settings_des),
                        icon = painterResource(R.drawable.skip_next_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.startPaused,
                        title = stringResource(R.string.start_paused_settings),
                        subtitle = stringResource(R.string.start_paused_settings_des),
                        icon = painterResource(R.drawable.pause_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.skipOpEnabled,
                        title = stringResource(R.string.video_skip_op),
                        subtitle = stringResource(R.string.enable_skip_op_from_database_des),
                        icon = painterResource(R.drawable.keyboard_double_arrow_right_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.autoSkipEnabled,
                        title = stringResource(R.string.auto_skip_popup_settings),
                        subtitle = stringResource(R.string.auto_skip_popup_settings_des),
                        icon = painterResource(R.drawable.skip_next_24px),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.player.autoSkipCountdown,
                        title = stringResource(R.string.auto_skip_countdown_settings),
                        subtitle = stringResource(R.string.auto_skip_countdown_settings_des),
                        icon = painterResource(R.drawable.hourglass_24),
                        valueRange = 0..10,
                        enabled = autoSkipEnabled,
                    ),
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = settings.player.autoSkipTypes,
                        title = stringResource(R.string.auto_skip_types_settings),
                        icon = painterResource(R.drawable.filter_alt_24px),
                        entries = SkipType.entries.associateWith { stringResource(it.res) },
                        enabled = autoSkipEnabled,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.autoRotateEnabled,
                        title = stringResource(R.string.auto_rotate_video),
                        subtitle = stringResource(R.string.auto_rotate_video_desc),
                        icon = painterResource(R.drawable.screen_rotation_alt_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.rotateButtonEnabled,
                        title = stringResource(R.string.rotate_video),
                        subtitle = stringResource(R.string.rotate_video_desc),
                        icon = painterResource(R.drawable.screen_rotation),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.previewBarEnabled,
                        enabled = isLayout(PHONE or EMULATOR),
                        title = stringResource(R.string.preview_seekbar),
                        subtitle = stringResource(R.string.preview_seekbar_desc),
                        icon = painterResource(R.drawable.picture_in_picture_center_24px),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.videoSoftwareDecoding,
                        title = stringResource(R.string.software_decoding_video),
                        subtitle = stringResource(R.string.software_decoding_desc),
                        icon = painterResource(R.drawable.memory_24px),
                        entries = persistentMapOf(
                            SoftwareDecoding.Automatic to stringResource(R.string.automatic),
                            SoftwareDecoding.Hardware to stringResource(R.string.hardware_decoding),
                            SoftwareDecoding.SoftwareThenHardware to stringResource(R.string.software_decoding),
                            SoftwareDecoding.HardwareThenSoftware to stringResource(R.string.hardware_then_software_decoding),
                        )
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.audioSoftwareDecoding,
                        title = stringResource(R.string.software_decoding_audio),
                        subtitle = stringResource(R.string.software_decoding_audio_desc),
                        icon = painterResource(R.drawable.no_sound),
                        entries = persistentMapOf(
                            SoftwareDecoding.Automatic to stringResource(R.string.automatic),
                            SoftwareDecoding.Hardware to stringResource(R.string.hardware_decoding),
                            SoftwareDecoding.SoftwareThenHardware to stringResource(R.string.software_decoding),
                            SoftwareDecoding.HardwareThenSoftware to stringResource(R.string.hardware_then_software_decoding),
                        )
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.extraBrightnessEnabled,
                        title = stringResource(R.string.extra_brightness_settings),
                        subtitle = stringResource(R.string.extra_brightness_settings_des),
                        icon = painterResource(R.drawable.light_mode_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.episodeSync,
                        title = stringResource(R.string.episode_sync_settings),
                        subtitle = stringResource(R.string.episode_sync_settings_des),
                        icon = painterResource(R.drawable.autorenew_24px)
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_gestures),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.swipeHorizontalEnabled,
                        title = stringResource(R.string.swipe_to_seek_settings),
                        subtitle = stringResource(R.string.swipe_to_seek_settings_des),
                        icon = painterResource(R.drawable.swipe_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.swipeVerticalEnabled,
                        title = stringResource(R.string.swipe_to_change_settings),
                        subtitle = stringResource(R.string.swipe_to_change_settings_des),
                        icon = painterResource(R.drawable.swipe_vertical_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.doubleTapToSeekEnabled,
                        title = stringResource(R.string.double_tap_to_seek_settings),
                        subtitle = stringResource(R.string.double_tap_to_seek_settings_des),
                        icon = painterResource(R.drawable.touch_double_24px),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.doubleTapToPauseEnabled,
                        title = stringResource(R.string.double_tap_to_pause_settings),
                        subtitle = stringResource(R.string.double_tap_to_pause_settings_des),
                        icon = painterResource(R.drawable.touch_double_24px),
                    ),

                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.player.doubleTapTime,
                        title = stringResource(R.string.double_tap_to_seek_amount_settings),
                        icon = painterResource(R.drawable.go_forward_30),
                        valueRange = 5..60,
                        //steps = 10,
                    ),
                )
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_android_tv),
                enabled = isLayout(TV or EMULATOR),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.player.tvSeekOnTime,
                        title = stringResource(R.string.android_tv_interface_on_seek_settings),
                        subtitle = stringResource(R.string.android_tv_interface_on_seek_settings_summary),
                        icon = painterResource(R.drawable.go_forward_30),
                        valueRange = 5..60,
                        //steps = 10,
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.player.tvSeekOffTime,
                        title = stringResource(R.string.android_tv_interface_off_seek_settings),
                        subtitle = stringResource(R.string.android_tv_interface_off_seek_settings_summary),
                        icon = painterResource(R.drawable.go_forward_30),
                        valueRange = 5..60,
                        //steps = 10,
                    ),
                )
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_player_layout),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.limitPlayerTitle,
                        title = stringResource(R.string.limit_title),
                        icon = painterResource(R.drawable.match_word_24px),
                        entries = integerArrayResource(R.array.limit_title_pref_values).zip(
                            stringArrayResource(R.array.limit_title_pref_names)
                        ).toMap()
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        enabled = isLayout(PHONE or EMULATOR),
                        preference = settings.player.hidePlayerControlNames,
                        icon = painterResource(R.drawable.visibility_off_24px),
                        title = stringResource(R.string.hide_player_control_names),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.showName,
                        icon = painterResource(R.drawable.label_24px),
                        title = stringResource(R.string.source_name),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.showMediaInfo,
                        icon = painterResource(R.drawable.movie_info_24px),
                        title = stringResource(R.string.video_info),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.showResolution,
                        title = stringResource(R.string.resolution),
                        icon = painterResource(R.drawable.high_res_24px),
                    ),

                    // Unsure if we want to have MultiSelectListPreference or boolean
                    /*Preference.PreferenceItem.MultiSelectListPreference(
                        preference = settings.player.showPlayerInfo,
                        title = stringResource(R.string.limit_title_rez),
                        icon = painterResource(R.drawable.ic_baseline_text_format_24),
                        entries = persistentMapOf(
                            ShowPlayerInfo.Name to stringResource(R.string.source_name),
                            ShowPlayerInfo.Resolution to stringResource(R.string.resolution),
                            ShowPlayerInfo.VideoInfo to stringResource(R.string.video_info),
                        )
                    ), */
                )
            ),
            Preference.PreferenceGroup(
                title = stringResource(R.string.pref_category_cache),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.player.tunneledPlayback,
                        title = stringResource(R.string.tunneled_playback),
                        subtitle = stringResource(R.string.tunneled_playback_desc),
                        icon = painterResource(R.drawable.subway)
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.bufferDiskMB,
                        title = stringResource(R.string.video_buffer_disk_settings),
                        subtitle = "%s\n" + stringResource(R.string.video_disk_description),
                        icon = painterResource(R.drawable.hard_drive_24px),
                        entries = integerArrayResource(R.array.video_buffer_size_values).zip(
                            stringArrayResource(R.array.video_buffer_size_names)
                        ).toMap()
                    ),

                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.bufferRamMB,
                        title = stringResource(R.string.video_buffer_size_settings),
                        subtitle = "%s\n" + stringResource(R.string.video_ram_description),
                        icon = painterResource(R.drawable.memory_alt_24px),
                        entries = integerArrayResource(R.array.video_buffer_size_values).zip(
                            stringArrayResource(R.array.video_buffer_size_names)
                        ).toMap()
                    ),

                    Preference.PreferenceItem.ListPreference(
                        preference = settings.player.bufferTimeSec,
                        title = stringResource(R.string.video_buffer_length_settings),
                        subtitle = "%s\n" + stringResource(R.string.video_ram_description),
                        icon = painterResource(R.drawable.history_toggle_off_24px),
                        entries = integerArrayResource(R.array.video_buffer_length_values).zip(
                            stringArrayResource(R.array.video_buffer_length_names)
                        ).toMap()
                    ),

                    Preference.PreferenceItem.TextPreference(
                        icon = painterResource(R.drawable.ic_baseline_delete_outline_24),
                        title = stringResource(R.string.video_buffer_clear_settings),
                        subtitle = formatShortFileSize(LocalContext.current, cacheSize),
                        onClick = {
                            ioSafe {
                                cacheDir.deleteRecursively()
                                cacheCleared += 1
                            }
                        })
                )
            ),

            Preference.PreferenceGroup(
                title = "Downloads",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.downloads.downloadEnabled,
                        title = "Enable Downloads",
                        subtitle = "Allow downloading content for offline viewing",
                        icon = painterResource(R.drawable.ic_download),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.downloads.downloadOverWifiOnly,
                        title = "Download over WiFi only",
                        subtitle = "Only download when connected to WiFi",
                        icon = painterResource(R.drawable.wifi_24px),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.downloads.maxConcurrentDownloads,
                        title = "Max Concurrent Downloads",
                        subtitle = "Number of downloads at the same time",
                        icon = painterResource(R.drawable.download_24px),
                        entries = mapOf(1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5"),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.downloads.autoDeleteAfterWatch,
                        title = "Auto-delete after watching",
                        subtitle = "Automatically delete downloads after you've watched them",
                        icon = painterResource(R.drawable.ic_baseline_delete_outline_24),
                    ),
                )
            ),

            Preference.PreferenceGroup(
                title = "Subtitles",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = settings.subtitles.autoDownloadSubtitles,
                        title = "Auto-download subtitles",
                        subtitle = "Automatically download subtitles for downloaded content",
                        icon = painterResource(R.drawable.subtitles_24px),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = settings.subtitles.subtitleLanguage,
                        title = "Subtitle language",
                        subtitle = "Preferred language for subtitles",
                        icon = painterResource(R.drawable.ic_baseline_language_24),
                        entries = mapOf(
                            "en" to "English",
                            "hi" to "Hindi",
                            "ta" to "Tamil",
                            "te" to "Telugu",
                            "ml" to "Malayalam",
                            "kn" to "Kannada",
                            "mr" to "Marathi",
                            "gu" to "Gujarati",
                            "bn" to "Bengali",
                            "pa" to "Punjabi",
                            "ur" to "Urdu",
                            "es" to "Spanish",
                            "fr" to "French",
                            "de" to "German",
                            "it" to "Italian",
                            "pt" to "Portuguese",
                            "ru" to "Russian",
                            "ja" to "Japanese",
                            "ko" to "Korean",
                            "zh" to "Chinese",
                        ),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = settings.subtitles.subtitleSize,
                        title = "Subtitle size",
                        subtitle = "Adjust subtitle text size",
                        icon = painterResource(R.drawable.format_size_24px),
                        valueRange = 12..32,
                    ),
                )
            ),

            )
    }
}
