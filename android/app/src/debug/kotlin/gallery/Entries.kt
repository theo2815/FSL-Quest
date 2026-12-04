package ph.fslquest.app.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject
import ph.fslquest.data.Text
import ph.fslquest.app.features.account.checkNameScreenSamples
import ph.fslquest.app.features.account.accountScreenSamples
import ph.fslquest.app.features.account.deleteAccountSheetSamples
import ph.fslquest.app.features.account.logOutSheetSamples
import ph.fslquest.app.features.practice.practiceScreenSamples
import ph.fslquest.app.features.progress.progressScreenSamples
import ph.fslquest.app.features.settings.settingsScreenSamples
import ph.fslquest.app.features.certificate.certificateNeedsAccountScreenSamples
import ph.fslquest.app.features.certificate.certificateScreenSamples
import ph.fslquest.app.features.account.privacyNoticeScreenSamples
import ph.fslquest.app.features.account.signUpReminderSheetSamples
import ph.fslquest.app.features.classes.cameraWrongSheetSamples
import ph.fslquest.app.features.classes.classPageScreenSamples
import ph.fslquest.app.features.classes.classWorkStartScreenSamples
import ph.fslquest.app.features.classes.examHandedInScreenSamples
import ph.fslquest.app.features.classes.examReviewScreenSamples
import ph.fslquest.app.features.classes.examStartScreenSamples
import ph.fslquest.app.features.classes.joinClassScreenSamples
import ph.fslquest.app.features.classes.joinConfirmScreenSamples
import ph.fslquest.app.features.classes.leaderboardScreenSamples
import ph.fslquest.app.features.classes.leaveClassSheetSamples
import ph.fslquest.app.features.classes.myResultsScreenSamples
import ph.fslquest.app.features.home.homeScreenSamples
import ph.fslquest.app.features.home.needsInternetSheetSamples
import ph.fslquest.app.features.home.questMapScreenSamples
import ph.fslquest.app.features.home.removedNoticeSheetSamples
import ph.fslquest.app.features.onboarding.languageScreenSamples
import ph.fslquest.app.features.onboarding.welcomeScreenSamples
import ph.fslquest.app.features.session.challengeResultScreenSamples
import ph.fslquest.app.features.session.challengeStartScreenSamples
import ph.fslquest.app.features.session.finalQuestResultScreenSamples
import ph.fslquest.app.features.session.finalQuestStartScreenSamples
import ph.fslquest.app.features.session.handInSheetSamples
import ph.fslquest.app.features.session.itemNotPassedScreenSamples
import ph.fslquest.app.features.session.learnScreenSamples
import ph.fslquest.app.features.session.lessonIntroScreenSamples
import ph.fslquest.app.features.session.matchScreenSamples
import ph.fslquest.app.features.session.quizResultScreenSamples
import ph.fslquest.app.features.session.watchPickScreenSamples
import ph.fslquest.app.features.session.cameraPermissionScreenSamples
import ph.fslquest.app.features.session.cameraProblemScreenSamples
import ph.fslquest.app.features.session.checkerLoadingScreenSamples
import ph.fslquest.app.features.session.signCheckReadyScreenSamples
import ph.fslquest.app.features.session.signingScreenSamples
import ph.fslquest.app.features.session.signPassedScreenSamples
import ph.fslquest.app.features.session.signMissedScreenSamples
import ph.fslquest.app.features.session.skippedScreenSamples
import ph.fslquest.app.features.session.lessonSummaryScreenSamples
import ph.fslquest.app.features.session.newBadgeSheetSamples
import ph.fslquest.app.features.teach.assignLessonScreenSamples
import ph.fslquest.app.features.teach.cancelExamSheetSamples
import ph.fslquest.app.features.teach.classSettingsScreenSamples
import ph.fslquest.app.features.teach.codeToolsSheetSamples
import ph.fslquest.app.features.teach.confirmSheetSamples
import ph.fslquest.app.features.teach.createClassScreenSamples
import ph.fslquest.app.features.teach.examPickScreenSamples
import ph.fslquest.app.features.teach.examRulesScreenSamples
import ph.fslquest.app.features.teach.exportGradesSheetSamples
import ph.fslquest.app.features.teach.lessonDetailsScreenSamples
import ph.fslquest.app.features.teach.lessonPickSignsScreenSamples
import ph.fslquest.app.features.teach.removeStudentSheetSamples
import ph.fslquest.app.features.teach.resetCodeSheetSamples
import ph.fslquest.app.features.teach.studentsScreenSamples
import ph.fslquest.app.features.teach.teachClassScreenSamples
import ph.fslquest.app.features.teach.teacherPassSheetSamples
import ph.fslquest.app.features.teach.classProgressScreenSamples
import ph.fslquest.app.features.teach.examResultsScreenSamples
import ph.fslquest.app.features.teach.attemptSheetSamples
import ph.fslquest.app.features.teach.flagsScreenSamples
import ph.fslquest.ui.gallery.ActionRowGallery
import ph.fslquest.ui.gallery.AppFrameGallery
import ph.fslquest.ui.gallery.NavTabsGallery
import ph.fslquest.ui.gallery.TopBarGallery
import ph.fslquest.ui.gallery.StepPartsGallery
import ph.fslquest.ui.gallery.FocusScreenGallery
import ph.fslquest.ui.gallery.CardScreenGallery
import ph.fslquest.ui.gallery.SheetGallery
import ph.fslquest.ui.gallery.SubNavGallery
import ph.fslquest.ui.gallery.BuilderLayoutGallery
import ph.fslquest.ui.gallery.CourseCardGallery
import ph.fslquest.ui.gallery.NextStepGallery
import ph.fslquest.ui.gallery.ListRowGallery
import ph.fslquest.ui.gallery.TableGallery
import ph.fslquest.ui.gallery.BigCodeGallery
import ph.fslquest.ui.gallery.FieldGallery
import ph.fslquest.ui.gallery.ChoiceRowGallery
import ph.fslquest.ui.gallery.SwitchGallery
import ph.fslquest.ui.gallery.DisclosureGallery
import ph.fslquest.ui.gallery.SignerBoxGallery
import ph.fslquest.ui.gallery.SignCardGallery
import ph.fslquest.ui.gallery.QuizOptionGallery
import ph.fslquest.ui.gallery.OptionGridGallery
import ph.fslquest.ui.gallery.MatchBoardGallery
import ph.fslquest.ui.gallery.CameraFrameGallery
import ph.fslquest.ui.gallery.HoldRingGallery
import ph.fslquest.ui.gallery.SkipForNowGallery
import ph.fslquest.ui.gallery.RewardBurstGallery
import ph.fslquest.ui.gallery.PathStopGallery
import ph.fslquest.ui.gallery.BadgeGallery
import ph.fslquest.ui.gallery.ButtonGallery
import ph.fslquest.ui.gallery.EmptyStateGallery
import ph.fslquest.ui.gallery.ErrorStateGallery
import ph.fslquest.ui.gallery.FactsGallery
import ph.fslquest.ui.gallery.GroupGallery
import ph.fslquest.ui.gallery.InlineStatusGallery
import ph.fslquest.ui.gallery.InstructionGallery
import ph.fslquest.ui.gallery.LoadingGallery
import ph.fslquest.ui.gallery.MascotGallery
import ph.fslquest.ui.gallery.NoteGallery
import ph.fslquest.ui.gallery.ProgressBarGallery
import ph.fslquest.ui.gallery.ResultLineGallery
import ph.fslquest.ui.gallery.StatusChipGallery
import ph.fslquest.ui.gallery.StarsGallery
import ph.fslquest.ui.gallery.IconGallery
import ph.fslquest.ui.gallery.Lines

// What the gallery shows (UB-10). Kotlin cannot find files by name, so each new file adds one line to a list below;
// GalleryListTest fails when a *Gallery.kt or *Samples.kt file is not listed.

/** Hands a screen's event its callback: `onStart = on("onStart")`. In the gallery it opens the state `leads` names. */
typealias On = (event: String) -> () -> Unit

/** One drawn state of a screen: its mockup state (`scr-09a`), where each event of the screen leads (a mockup state, or null), and the screen drawn with it. */
class Sample(val mockup: String, val leads: Map<String, String?> = emptyMap(), val draw: @Composable (text: Text, on: On) -> Unit)

/** A screen's sample file: `val homeSamples = Samples("FSLQ-SAMPLE", listOf(Sample(mockup = "scr-09a") { text, on -> ... }))`.
 *  The marker is data, so tools/no_samples.py finds it in any build that took a sample in. */
class Samples(val marker: String, val list: List<Sample>)

enum class Kind { UI, SCREEN, FIXTURE }

class Entry(
    val path: String,
    val kind: Kind,
    val title: String,
    /** The screen ID (SCR-09) of a screen sample. */
    val screen: String? = null,
    val leads: Map<String, String?> = emptyMap(),
    val draw: @Composable (text: Text, on: On) -> Unit,
)

/** A ui piece's entry; the app hands it the words, since :ui cannot see :data. */
fun piece(name: String, draw: @Composable (text: Text) -> Unit) = Entry("ui/$name", Kind.UI, name, draw = { text, _ -> draw(text) })

/**
 * A ui entry's words by the key's name, in [text]'s language, read from the same text files as [Text] (the build copies
 * them into the assets). :ui cannot see :data's typed keys (UB-17); a key that does not exist throws, so the gallery
 * checks fail on it.
 */
@Composable
fun lines(text: Text): Lines {
    val assets = LocalContext.current.assets
    val files = remember(assets) {
        assets.list("text").orEmpty().filter { it.endsWith(".json") }
            .map { name -> JSONObject(assets.open("text/$name").bufferedReader().use { it.readText() }) }
    }
    return remember(files, text.lang) {
        Lines { key, slots ->
            val file = files.firstOrNull { it.has(key) } ?: error("no text key $key")
            Text.fill(file.getJSONObject(key).getString(text.lang.code), slots.toMap())
        }
    }
}

/** Every ui piece: android/ui/src/debug/kotlin/gallery/<Piece>Gallery.kt. One line per piece. */
val pieces: List<Entry> = listOf(
    piece("Icon") { IconGallery() },
    piece("ActionRow") { text -> ActionRowGallery(lines(text)) },
    piece("Badge") { text -> BadgeGallery(lines(text)) },
    piece("Button") { text -> ButtonGallery(lines(text)) },
    piece("EmptyState") { text -> EmptyStateGallery(lines(text)) },
    piece("ErrorState") { text -> ErrorStateGallery(lines(text)) },
    piece("Facts") { text -> FactsGallery(lines(text)) },
    piece("Group") { text -> GroupGallery(lines(text)) },
    piece("InlineStatus") { text -> InlineStatusGallery(lines(text)) },
    piece("Instruction") { text -> InstructionGallery(lines(text)) },
    piece("Loading") { text -> LoadingGallery(lines(text)) },
    piece("Mascot") { text -> MascotGallery(lines(text)) },
    piece("Note") { text -> NoteGallery(lines(text)) },
    piece("ProgressBar") { text -> ProgressBarGallery(lines(text)) },
    piece("ResultLine") { text -> ResultLineGallery(lines(text)) },
    piece("StatusChip") { text -> StatusChipGallery(lines(text)) },
    piece("Stars") { text -> StarsGallery(lines(text)) },
    piece("AppFrame") { text -> AppFrameGallery(lines(text)) },
    piece("NavTabs") { text -> NavTabsGallery(lines(text)) },
    piece("TopBar") { text -> TopBarGallery(lines(text)) },
    piece("StepParts") { text -> StepPartsGallery(lines(text)) },
    piece("FocusScreen") { text -> FocusScreenGallery(lines(text)) },
    piece("CardScreen") { text -> CardScreenGallery(lines(text)) },
    piece("Sheet") { text -> SheetGallery(lines(text)) },
    piece("SubNav") { text -> SubNavGallery(lines(text)) },
    piece("BuilderLayout") { text -> BuilderLayoutGallery(lines(text)) },
    piece("CourseCard") { text -> CourseCardGallery(lines(text)) },
    piece("NextStep") { text -> NextStepGallery(lines(text)) },
    piece("ListRow") { text -> ListRowGallery(lines(text)) },
    piece("Table") { text -> TableGallery(lines(text)) },
    piece("Disclosure") { text -> DisclosureGallery(lines(text)) },
    piece("BigCode") { text -> BigCodeGallery(lines(text)) },
    piece("Field") { text -> FieldGallery(lines(text)) },
    piece("ChoiceRow") { text -> ChoiceRowGallery(lines(text)) },
    piece("Switch") { text -> SwitchGallery(lines(text)) },
    piece("SignerBox") { text -> SignerBoxGallery(lines(text)) },
    piece("SignCard") { text -> SignCardGallery(lines(text)) },
    piece("QuizOption") { text -> QuizOptionGallery(lines(text)) },
    piece("OptionGrid") { text -> OptionGridGallery(lines(text)) },
    piece("MatchBoard") { text -> MatchBoardGallery(lines(text)) },
    piece("CameraFrame") { text -> CameraFrameGallery(lines(text)) },
    piece("HoldRing") { text -> HoldRingGallery(lines(text)) },
    piece("SkipForNow") { text -> SkipForNowGallery(lines(text)) },
    piece("RewardBurst") { text -> RewardBurstGallery(lines(text)) },
    piece("PathStop") { text -> PathStopGallery(lines(text)) },
)

/** Every screen's sample file: android/app/src/debug/kotlin/features/<feature>/<Name>Samples.kt. One line per file. */
val sampleFiles: List<Samples> = listOf(
    languageScreenSamples,
    welcomeScreenSamples,
    privacyNoticeScreenSamples,
    checkNameScreenSamples,
    signUpReminderSheetSamples,
    lessonIntroScreenSamples,
    learnScreenSamples,
    watchPickScreenSamples,
    matchScreenSamples,
    quizResultScreenSamples,
    cameraPermissionScreenSamples,
    cameraProblemScreenSamples,
    checkerLoadingScreenSamples,
    signCheckReadyScreenSamples,
    signingScreenSamples,
    signPassedScreenSamples,
    signMissedScreenSamples,
    skippedScreenSamples,
    lessonSummaryScreenSamples,
    newBadgeSheetSamples,
    challengeStartScreenSamples,
    challengeResultScreenSamples,
    finalQuestStartScreenSamples,
    itemNotPassedScreenSamples,
    finalQuestResultScreenSamples,
    certificateScreenSamples,
    certificateNeedsAccountScreenSamples,
    homeScreenSamples,
    questMapScreenSamples,
    needsInternetSheetSamples,
    progressScreenSamples,
    practiceScreenSamples,
    settingsScreenSamples,
    accountScreenSamples,
    logOutSheetSamples,
    deleteAccountSheetSamples,
    joinClassScreenSamples,
    joinConfirmScreenSamples,
    classPageScreenSamples,
    classWorkStartScreenSamples,
    examStartScreenSamples,
    handInSheetSamples,
    examHandedInScreenSamples,
    examReviewScreenSamples,
    leaderboardScreenSamples,
    cameraWrongSheetSamples,
    myResultsScreenSamples,
    leaveClassSheetSamples,
    removedNoticeSheetSamples,
    createClassScreenSamples,
    teachClassScreenSamples,
    codeToolsSheetSamples,
    resetCodeSheetSamples,
    studentsScreenSamples,
    removeStudentSheetSamples,
    lessonPickSignsScreenSamples,
    lessonDetailsScreenSamples,
    confirmSheetSamples,
    assignLessonScreenSamples,
    examPickScreenSamples,
    examRulesScreenSamples,
    cancelExamSheetSamples,
    teacherPassSheetSamples,
    classProgressScreenSamples,
    examResultsScreenSamples,
    attemptSheetSamples,
    flagsScreenSamples,
    classSettingsScreenSamples,
    exportGradesSheetSamples,
)

val entries: List<Entry> = pieces + sampleFiles.flatMap { file ->
    file.list.map { s ->
        val screen = Regex("""^scr-(\d+)""").find(s.mockup)!!.groupValues[1].let { "SCR-$it" }
        Entry("screen/${s.mockup}", Kind.SCREEN, "$screen ${s.mockup}", screen, s.leads, s.draw)
    }
}
