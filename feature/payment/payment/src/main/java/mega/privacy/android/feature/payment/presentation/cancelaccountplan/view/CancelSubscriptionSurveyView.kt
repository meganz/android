package mega.privacy.android.feature.payment.presentation.cancelaccountplan.view

import mega.privacy.android.shared.resources.R as SharedR
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mega.privacy.android.shared.original.core.ui.controls.banners.PromptMessageBanner
import mega.privacy.android.shared.original.core.ui.controls.buttons.MegaCheckbox
import mega.privacy.android.shared.original.core.ui.controls.buttons.RaisedDefaultMegaButton
import mega.privacy.android.shared.original.core.ui.controls.buttons.TextMegaButton
import mega.privacy.android.shared.original.core.ui.controls.controlssliders.MegaRadioButton
import mega.privacy.android.shared.original.core.ui.controls.text.MegaText
import mega.privacy.android.shared.original.core.ui.controls.textfields.GenericDescriptionWithCharacterLimitTextField
import mega.privacy.android.shared.original.core.ui.controls.textfields.TextFieldTextChangeEffect
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemeTabletLandscapePreviews
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemeTabletPortraitPreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.extensions.h6Medium
import mega.privacy.android.shared.original.core.ui.theme.extensions.subtitle1medium
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.payment.presentation.cancelaccountplan.model.UICancellationSurveyAnswer
import mega.privacy.android.shared.original.core.ui.utils.isScreenOrientationLandscape

@Composable
internal fun CancelSubscriptionSurveyView(
    possibleCancellationReasons: List<UICancellationSurveyAnswer>,
    onCancelSubscriptionButtonClicked: (String, Int) -> Unit,
    onDoNotCancelButtonClicked: () -> Unit,
) {

    var showError by rememberSaveable { mutableStateOf(false) }
    var allowContact by rememberSaveable { mutableStateOf(false) }
    var selectedOptionId by rememberSaveable { mutableIntStateOf(NONE) }
    var selectedOptionResourceId by rememberSaveable { mutableStateOf<Int?>(null) }
    val othersDescriptionState = rememberTextFieldState()
    var othersErrorResourceId by rememberSaveable { mutableStateOf<Int?>(null) }
    TextFieldTextChangeEffect(state = othersDescriptionState) { othersErrorResourceId = null }
    val scrollState = rememberScrollState()
    val selectedOptionString = selectedOptionResourceId?.let { stringResource(id = it) } ?: ""

    val horizontalPadding = if (isScreenOrientationLandscape()) 48.dp else 24.dp

    Column(
        modifier = Modifier
            .systemBarsPadding()
            .fillMaxSize()
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = CONTENT_MAX_WIDTH.dp)
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MegaText(
                text = stringResource(id = SharedR.string.account_cancel_subscription_survey_title),
                textColor = TextColor.Primary,
                style = MaterialTheme.typography.h6Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 30.dp)
                    .testTag(TITLE_TEST_TAG),
            )
            MegaText(
                text = stringResource(id = SharedR.string.account_cancel_subscription_survey_cancellation_message),
                textColor = TextColor.Secondary,
                style = MaterialTheme.typography.subtitle1medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 20.dp)
                    .testTag(SUBTITLE_TEST_TAG),
            )

            if (showError) {
                PromptMessageBanner(
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .testTag(PROMPT_MESSAGE_BANNER_TEST_TAG),
                    message = stringResource(
                        id = SharedR.string.account_cancel_subscription_survey_no_reason_selected
                    )
                )
            }

            SurveyOptions(
                possibleCancellationReasons = possibleCancellationReasons,
                selectedOptionId = selectedOptionId,
                onItemClicked = { reason ->
                    selectedOptionId = reason.answerId
                    selectedOptionResourceId =
                        if (selectedOptionId == UICancellationSurveyAnswer.Answer8.answerId) {
                            null
                        } else {
                            reason.answerValue
                        }
                    showError = false
                    othersErrorResourceId = null
                },
                modifier = Modifier
                    .padding(top = 20.dp)
                    .testTag(SURVEY_OPTIONS_GROUP_TEST_TAG)
            )

            if (selectedOptionId == possibleCancellationReasons.last().answerId) {
                GenericDescriptionWithCharacterLimitTextField(
                    maxCharacterLimit = MAX_CHARACTER_LIMIT,
                    errorMessage = othersErrorResourceId?.let { stringResource(id = it) },
                    state = othersDescriptionState,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .testTag(CANCEL_SUBSCRIPTION_SURVEY_OTHER_TEXT_FIELD_TEST_TAG),
                    initiallyFocused = true,
                    onClearText = { othersErrorResourceId = null }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MegaCheckbox(
                    checked = allowContact,
                    onCheckedChange = { allowContact = it },
                    rounded = false,
                    modifier = Modifier
                        .size(20.dp)
                        .testTag(CANCEL_SUBSCRIPTION_SURVEY_ALLOW_CONTACT_CHECKBOX_TEST_TAG),
                )
                MegaText(
                    text = stringResource(id = SharedR.string.account_cancel_subscription_survey_allow_contact),
                    textColor = TextColor.Primary,
                    style = MaterialTheme.typography.subtitle1medium,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .testTag(CANCEL_SUBSCRIPTION_SURVEY_ALLOW_CONTACT_TEXT_TEST_TAG),
                )
            }
            Column {
                RaisedDefaultMegaButton(
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .fillMaxWidth()
                        .testTag(CANCEL_SUBSCRIPTION_BUTTON_TEST_TAG),
                    text = stringResource(
                        id = SharedR.string.account_cancel_subscription_survey_cancel_button
                    ),
                    onClick = {
                        when (selectedOptionId) {
                            NONE -> showError = true
                            UICancellationSurveyAnswer.Answer8.answerId -> {
                                val othersDescriptionText = othersDescriptionState.text.toString()
                                showError = false
                                othersErrorResourceId =
                                    if (othersDescriptionText.length < MIN_CHARACTER_LIMIT) {
                                        getOtherErrorMessageResource(othersDescriptionText)
                                    } else {
                                        null
                                    }

                                if (othersDescriptionText.length <= MAX_CHARACTER_LIMIT && othersErrorResourceId == null) {
                                    onCancelSubscriptionButtonClicked(
                                        othersDescriptionText,
                                        if (allowContact) 1 else 0
                                    )
                                }
                            }

                            else -> {
                                showError = false
                                onCancelSubscriptionButtonClicked(
                                    "$selectedOptionId - $selectedOptionString",
                                    if (allowContact) 1 else 0
                                )
                            }
                        }
                    },
                )
                TextMegaButton(
                    textId = SharedR.string.account_cancel_subscription_survey_do_not_cancel_button,
                    onClick = onDoNotCancelButtonClicked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag(DO_NOT_CANCELLATION_BUTTON_TEST_TAG),
                )
            }
        }
    }
}

private fun getOtherErrorMessageResource(
    othersDescriptionText: String,
): Int {
    return if (othersDescriptionText.isEmpty()) {
        SharedR.string.account_cancel_subscription_survey_enter_details
    } else {
        SharedR.string.account_cancel_subscription_survey_minimum_character_limit
    }
}

@Composable
internal fun SurveyOptions(
    possibleCancellationReasons: List<UICancellationSurveyAnswer>,
    onItemClicked: (UICancellationSurveyAnswer) -> Unit,
    selectedOptionId: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.selectableGroup()) {
        possibleCancellationReasons.forEach { reason ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .align(Alignment.CenterHorizontally)
                    .selectable(
                        selected = (reason.answerId == selectedOptionId),
                        onClick = {
                            onItemClicked(reason)
                        },
                        role = Role.RadioButton
                    )
                    .testTag(SURVEY_OPTIONS_ROW_TEST_TAG)
            ) {
                MegaRadioButton(
                    selected = (reason.answerId == selectedOptionId),
                    onClick = {
                        onItemClicked(reason)
                    },
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.CenterVertically)
                        .testTag(SURVEY_OPTIONS_OPTION_RADIO_TEST_TAG),
                )
                MegaText(
                    text = stringResource(id = reason.answerValue),
                    textColor = TextColor.Secondary,
                    style = MaterialTheme.typography.body1,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(start = 8.dp)
                        .testTag(SURVEY_OPTIONS_OPTION_TEXT_TEST_TAG),
                )
            }
        }
    }
}

@Composable
@CombinedThemePreviews
@CombinedThemeTabletLandscapePreviews
@CombinedThemeTabletPortraitPreviews
private fun CancelSubscriptionSurveyViewPreview() {
    val possibleCancellationReasons = listOf(
        UICancellationSurveyAnswer.Answer1,
        UICancellationSurveyAnswer.Answer2,
        UICancellationSurveyAnswer.Answer3,
        UICancellationSurveyAnswer.Answer4,
        UICancellationSurveyAnswer.Answer5,
        UICancellationSurveyAnswer.Answer6,
        UICancellationSurveyAnswer.Answer7,
        UICancellationSurveyAnswer.Answer9,
        UICancellationSurveyAnswer.Answer10,
    ).shuffled() + UICancellationSurveyAnswer.Answer8
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        CancelSubscriptionSurveyView(
            possibleCancellationReasons = possibleCancellationReasons,
            onCancelSubscriptionButtonClicked = { _, _ -> },
            onDoNotCancelButtonClicked = {},
        )
    }
}

private const val NONE = -1
internal const val MAX_CHARACTER_LIMIT = 120
internal const val MIN_CHARACTER_LIMIT = 10

internal const val SURVEY_OPTIONS_GROUP_TEST_TAG =
    "cancel_subscription_survey_view:options_group"
internal const val SURVEY_OPTIONS_OPTION_RADIO_TEST_TAG =
    "survey_options:mega_radio_button"
internal const val SURVEY_OPTIONS_OPTION_TEXT_TEST_TAG =
    "survey_options:option_text"
internal const val CANCEL_SUBSCRIPTION_SURVEY_OTHER_TEXT_FIELD_TEST_TAG =
    "cancel_subscription_survey_view:text_field_with_character_limit"
internal const val CANCEL_SUBSCRIPTION_SURVEY_ALLOW_CONTACT_CHECKBOX_TEST_TAG =
    "cancel_subscription_survey_view:allow_contact_checkbox"
internal const val CANCEL_SUBSCRIPTION_SURVEY_ALLOW_CONTACT_TEXT_TEST_TAG =
    "cancel_subscription_survey_view:allow_contact_text"
internal const val PROMPT_MESSAGE_BANNER_TEST_TAG =
    "cancel_subscription_survey_view:prompt_message_banner"
internal const val CANCEL_SUBSCRIPTION_BUTTON_TEST_TAG =
    "cancel_subscription_survey_view:cancel_subscription_button"
internal const val DO_NOT_CANCELLATION_BUTTON_TEST_TAG =
    "cancel_subscription_survey_view:do_not_cancel_button"
internal const val SUBTITLE_TEST_TAG =
    "cancel_subscription_survey_view:text_subtitle"
internal const val TITLE_TEST_TAG =
    "cancel_subscription_survey_view:text_title"
internal const val SURVEY_OPTIONS_ROW_TEST_TAG =
    "survey_options:row"
