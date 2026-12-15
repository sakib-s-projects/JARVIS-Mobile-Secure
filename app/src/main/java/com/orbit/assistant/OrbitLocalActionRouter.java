package com.orbit.assistant;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * JARVIS Local AI's semantic device actions: a local-only path for device instructions.
 *
 * <p>Orbit's deterministic parsers are fast, offline and exact, and they will never cover every way
 * a person phrases something. "Kill the torch", "this is way too loud, bring it down some" and
 * "could you make the screen a little dimmer" are all ordinary instructions and none of them
 * matches a regex Orbit would want to write. Before this, each of them cost a network round trip to
 * a cloud model to do something the phone could have done itself.
 *
 * <p>So there is now a small model on the device whose only job is to turn one short instruction
 * into normalized JARVIS actions - one, or up to three, or a request to undo what JARVIS just
 * changed. It is a local semantic helper, not a cloud-routing fallback:
 *
 * <ol>
 *   <li>{@link LocalCommandRouter} and the other deterministic routers run first and keep every
 *       request they can handle. "Flashlight on" never wakes a neural network.</li>
 *   <li>This runs only when the action model is installed and enabled, and only when the message
 *       already looks like an instruction about something Orbit can actually control.</li>
 *   <li>Whatever the model writes goes through {@link LocalActionSchema}, which builds Orbit's own
 *       action from checked values or rejects the output entirely.</li>
 *   <li>The action runs on the same {@link DeviceActionExecutor} every other path uses. There is no
 *       second implementation of anything.</li>
 *   <li>Any refusal, malformed output, component failure or timeout remains local and reports
 *       that the device command could not be safely interpreted. It is never forwarded to Cloud AI.</li>
 * </ol>
 *
 * <p>The model never sees a conversation, never produces prose the user reads, and never controls
 * Android. It reads one sentence and writes one small JSON object, and Orbit decides what that is
 * worth.
 */
public final class OrbitLocalActionRouter {
    private OrbitLocalActionRouter() {}

    /** How long Orbit waits for the small model before giving the request to the provider. */
    static final long TIMEOUT_MS = 6000L;
    /** Past this, a message is a conversation rather than an instruction. */
    static final int MAX_LENGTH = 140;

    /**
     * The subjects the Beta 1 allowlist can actually act on.
     *
     * <p>The gate that stops ordinary chat reaching the model at all. A message that mentions none
     * of these could not produce an allowed action even if the model tried, so running inference on
     * it would be pure cost.
     */
    private static final Pattern ACTIONABLE_SUBJECT = Pattern.compile(
            "\\b(flashlight|torch|light on|light off|brightness|screen|display|dimmer|dim|brighter|"
                    + "volume|loud|louder|quiet|quieter|sound|do not disturb|ringer|silent|silence|"
                    + "vibrate|timer|countdown|alarm|wake me|music|song|track|playing|playback|"
                    + "pause|resume|skip|settings|open|launch|start|pull up|fire up|bring up|"
                    + "bluetooth|wifi|wi-fi|internet|mobile data|"
                    // A duration with no other cue is how people ask for a timer: "give me ten
                    // minutes for the pasta" names nothing else Orbit could act on.
                    + "seconds?|minutes?|hours?)\\b");

    /**
     * Phrasings that are questions or discussion rather than instructions.
     *
     * <p>Deliberately more than {@link LanguageNormalizer#isConceptualQuestion}: "what's my
     * brightness" is already answered by {@link DeviceStatusRouter}, and anything else that opens
     * like a question is a conversation the provider should have.
     */
    private static final Pattern NOT_AN_INSTRUCTION = Pattern.compile(
            "^(?:what|why|when|who|which|whats|how come|tell me about|explain|do you|does it|"
                    + "did you|is there|are there|should i|could i|can i)\\b");

    /** Bengali explanatory questions must not be mistaken for device commands. */
    private static final Pattern BENGALI_NOT_AN_INSTRUCTION = Pattern.compile(
            "^(?:কেন|কিভাবে|কীভাবে|কী|কি|কোন|কখন|কার|কাকে|কোথায়|কোথায়)(?:\\s|$)"
                    + "|(?:\\s)(?:কেন|কিভাবে|কীভাবে|কী\\s+করে|কি\\s+করে|কোথায়|কোথায়)(?:\\s|$)");

    /** Bengali device-action subjects for the existing optional local action model. */
    private static final Pattern BENGALI_ACTIONABLE_SUBJECT = Pattern.compile(
            "(?<![\\p{L}\\p{N}\\p{M}_])(?:টর্চ|ফ্ল্যাশলাইট|ফ্ল্যাশ|লাইট|"
                    + "ব্রাইটনেস|উজ্জ্বলতা|স্ক্রিন|ডিসপ্লে|আলো|ভলিউম|শব্দ|আওয়াজ|আওয়াজ|সাউন্ড|"
                    + "বিরক্ত\\s+করো\\s+না|ডু\\s+নট\\s+ডিস্টার্ব|ডিএনডি|"
                    + "নোটিফিকেশন|ফোকাস|রিংটোন|রিং|সাইলেন্ট|নীরব|ভাইব্রেট|গান|মিউজিক|প্লে|পজ|"
                    + "পডকাস্ট|টাইমার|সেকেন্ড|মিনিট|ঘণ্টা|ঘন্টা|অ্যালার্ম|এলার্ম|জাগাও|"
                    + "সেটিংস|খোলো|চালু\\s+করো|ওপেন\\s+করো|অ্যাপ|হোম|বের\\s+হও|"
                    + "ওয়াই-?ফাই|ওয়াই-?ফাই|ইন্টারনেট|মোবাইল\\s+ডাটা|মোবাইল\\s+ডেটা|ব্লুটুথ)"
                    + "(?:টা|টি|এর|ে|কে|তে|গুলো|গুলি)?"
                    + "(?![\\p{L}\\p{N}\\p{M}_])");

    /** A Bengali subject alone is not a command; require an explicit action verb as well. */
    private static final Pattern BENGALI_ACTION_VERB = Pattern.compile(
            "(?:জ্বালাও|জ্বালিয়ে\\s+দাও|জ্বালিয়ে\\s+দাও|নিভাও|বন্ধ\\s+করো|বন্ধ\\s+করে\\s+দাও|"
                    + "অফ\\s+করো|অফ\\s+করে\\s+দাও|অন\\s+করো|অন\\s+করে\\s+দাও|"
                    + "চালু\\s+করো|চালু\\s+করে\\s+দাও|কমাও|কম\\s+করো|কমিয়ে\\s+দাও|"
                    + "কমিয়ে\\s+দাও|বাড়াও|বাড়াও|বাড়িয়ে\\s+দাও|বাড়িয়ে\\s+দাও|"
                    + "সাইলেন্ট\\s+করো|নীরব\\s+করো|ভাইব্রেট\\s+করো|চালাও|থামাও|"
                    + "পজ\\s+করো|প্লে\\s+করো|পরের\\s+গান|আগের\\s+গান|সেট\\s+করো|সেট\\s+করে\\s+দাও|"
                    + "খুলে\\s+দাও|খোলো|যাও|বের\\s+হও|দাও|দিয়ে\\s+দাও|দিয়ে\\s+দাও|"
                    + "(?:turn\\s+on|turn\\s+off|on|off|up|down|increase|decrease|lower|raise|dim|"
                    + "brighten|mute|unmute|pause|play|stop|next|previous|open|launch|start|set)"
                    + "\\s+(?:করো|করে\\s+দাও|দাও))");

    private static final Pattern BENGALI_TEXT = Pattern.compile("[\\u0980-\\u09FF]");

    /** Day words {@code SET_ALARM} cannot represent, so an alarm naming one is refused. */
    private static final Pattern ALARM_NAMES_A_DAY = Pattern.compile(
            "\\b(tomorrow|tonight|monday|tuesday|wednesday|thursday|friday|saturday|sunday|"
                    + "weekday|weekdays|weekend|every day|everyday|daily|next week|in \\d+ days?)\\b");

    // ---- availability -----------------------------------------------------------------------------

    /** Whether the action model is installed, enabled, and reachable right now. */
    public static boolean available(Context context) {
        if (context == null) return false;
        if (!Prefs.localDeviceActions(context)) return false;
        if (!OrbitLocalComponent.isUsable(context)) return false;
        OrbitLocalStatus status = OrbitLocalProvider.cachedStatus(context);
        return status != null && status.actionModelReady();
    }

    /**
     * Whether a message is worth handing to the action model.
     *
     * <p>Pure text, so the whole gate can be exercised without a device. This is the rule that
     * keeps normal conversation away from the model: it has to be short, has to name something
     * Orbit can control, and must not open like a question.
     */
    public static boolean looksActionable(String raw) {
        String q = LanguageNormalizer.stripPoliteness(LanguageNormalizer.canonical(raw));
        if (q.isEmpty() || q.length() > MAX_LENGTH) return false;
        if (LanguageNormalizer.isConceptualQuestion(q)) return false;
        if (NOT_AN_INSTRUCTION.matcher(q).find()
                || BENGALI_NOT_AN_INSTRUCTION.matcher(q).find()) return false;
        boolean hasBengali = BENGALI_TEXT.matcher(q).find();
        if (hasBengali) {
            boolean hasActionSubject = ACTIONABLE_SUBJECT.matcher(q).find()
                    || BENGALI_ACTIONABLE_SUBJECT.matcher(q).find();
            return hasActionSubject && BENGALI_ACTION_VERB.matcher(q).find();
        }
        return ACTIONABLE_SUBJECT.matcher(q).find();
    }

    /** Whether this request should be offered to the action model before the provider. */
    public static boolean shouldTry(Context context, String prompt) {
        return available(context)
                && (looksActionable(prompt) || looksLikeRecentFollowUp(prompt));
    }

    /** Words that make a sentence about undoing a change rather than about something new. */
    private static final Pattern UNDO_WORDS = Pattern.compile(
            "\\b(undo|revert|reverse|back|before|how it was|the way it was)\\b");

    /**
     * A short follow-up about something Orbit just changed, which only makes sense while Orbit
     * remembers a change. "Actually, go back to how it was" names nothing Orbit controls, so the
     * ordinary gate would never offer it to the model; this lets it through while, and only while,
     * there is a recorded change for it to refer to.
     */
    static boolean looksLikeRecentFollowUp(String raw) {
        if (!RecentActionContext.hasRecent()) return false;
        String q = LanguageNormalizer.stripPoliteness(LanguageNormalizer.canonical(raw));
        if (q.isEmpty() || q.length() > 80) return false;
        if (LanguageNormalizer.isConceptualQuestion(q) || NOT_AN_INSTRUCTION.matcher(q).find()) {
            return false;
        }
        return UNDO_WORDS.matcher(q).find();
    }

    // ---- the attempt ------------------------------------------------------------------------------

    /**
     * Runs one local action-model attempt, then either answers or reports a local failure.
     *
     * <p>Every non-action outcome (refusal, malformed output, unreachable component, model failure,
     * or timeout) remains local. It must not silently send a device command to a cloud provider. A
     * request never disappears into this path.
     */
    public static void handle(Context context, String prompt,
                              AssistantClient.Callback callback) {
        final Context app = context.getApplicationContext();
        final AtomicBoolean settled = new AtomicBoolean(false);
        final long startedAt = System.currentTimeMillis();

        final Runnable reportLocalFailure = () -> {
            if (settled.compareAndSet(false, true)) {
                callback.onError("I couldn't safely interpret that device command locally. "
                        + "No cloud request was sent. Please try a clearer command or choose "
                        + "a cloud provider explicitly for a general question.");
            }
        };

        // The model is small and the prompt is one sentence, so this should take well under a
        // second. The deadline exists for the case where it does not: a device command must never
        // be the slowest thing Orbit does.
        TIMER.schedule(() -> {
            if (!settled.get()) {
                DiagnosticStore.recordLocalAction(app, "provider", "", "timeout",
                        System.currentTimeMillis() - startedAt);
                OrbitLocalClient.cancelActionGeneration(app);
                reportLocalFailure.run();
            }
        }, TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);

        OrbitLocalClient.generateAction(app, buildPrompt(app, prompt),
                new OrbitLocalClient.StreamCallback() {
                    @Override public void onPartial(String cumulativeText) {
                        // Nothing. Structured output has no meaning until it is complete, and none
                        // of it is ever shown to the user.
                    }

                    @Override public void onDone(String fullText) {
                        if (settled.get()) return;
                        long took = System.currentTimeMillis() - startedAt;
                        Decision decision = decide(prompt, fullText, resolver(app));
                        if (decision.reply == null) {
                            DiagnosticStore.recordLocalAction(app, "provider", "",
                                    decision.outcome, took);
                            reportLocalFailure.run();
                            return;
                        }
                        if (!settled.compareAndSet(false, true)) return;
                        DiagnosticStore.recordLocalAction(app, "local-action-model",
                                decision.category, decision.outcome, took);
                        callback.onSuccess(decision.reply);
                    }

                    @Override public void onError(String message) {
                        DiagnosticStore.recordLocalAction(app, "provider", "", "model-error",
                                System.currentTimeMillis() - startedAt);
                        reportLocalFailure.run();
                    }
                });
    }

    /** What Orbit makes of one model output: a reply to give, or null to hand the request on. */
    static final class Decision {
        final AssistantReply reply;
        /** A Diagnostics token: "accepted", "clarify", "refused", or a schema rejection. */
        final String outcome;
        final String category;

        Decision(AssistantReply reply, String outcome, String category) {
            this.reply = reply;
            this.outcome = outcome == null ? "" : outcome;
            this.category = category == null ? "" : category;
        }
    }

    /**
     * Turns raw model output into Orbit's answer, or into nothing.
     *
     * <p>Pure apart from reading {@link RecentActionContext}, so every branch is testable without a
     * model. The model's output is only ever evidence: a plan is rebuilt by
     * {@link LocalActionSchema#validatePlan}, and an undo request is answered from what Orbit
     * itself recorded, or by asking when that record holds more than one change.
     */
    static Decision decide(String prompt, String rawOutput, LocalActionSchema.AppResolver apps) {
        LocalActionSchema.Plan plan = LocalActionSchema.validatePlan(rawOutput, apps, prompt);
        if (!plan.accepted()) return new Decision(null, plan.rejection, "");

        if (plan.undoLast) {
            String q = LanguageNormalizer.stripPoliteness(LanguageNormalizer.canonical(prompt));
            // The model may only classify a sentence that already sounds like an undo; it cannot
            // turn "never mind" into a change to the phone.
            if (!UNDO_WORDS.matcher(q).find()) return new Decision(null, "refused", "");
            if (RecentActionContext.isAmbiguous()) {
                return new Decision(new AssistantReply(RecentActionContext.clarification()),
                        "clarify", "undo");
            }
            RecentActionContext.Restore restore = RecentActionContext.restore();
            if (restore == null) return new Decision(null, "no-recent-action", "");
            List<AssistantReply.Action> actions = new ArrayList<>();
            actions.add(restore.action);
            return new Decision(new AssistantReply(restore.spoken, actions), "accepted", "undo");
        }

        StringBuilder spoken = new StringBuilder();
        for (AssistantReply.Action action : plan.actions) {
            if (refusedByOrbit(prompt, action)) return new Decision(null, "refused", "");
            if (spoken.length() > 0) spoken.append(' ');
            spoken.append(speak(action));
        }
        return new Decision(new AssistantReply(spoken.toString(), new ArrayList<>(plan.actions)),
                "accepted", plan.category);
    }

    /** One shared timer for every action attempt. Daemon, so it never holds the process open. */
    private static final java.util.concurrent.ScheduledExecutorService TIMER =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "orbit-local-action-timeout");
                thread.setDaemon(true);
                return thread;
            });

    /**
     * Orbit's own last word on a validated action.
     *
     * <p>{@link LocalActionSchema} decides whether an action is well-formed and safe. This decides
     * whether Orbit is willing to claim it did what was asked, and there is exactly one rule so
     * far: {@code SET_ALARM} carries an hour and a minute and nothing else, so an instruction that
     * names a day is something Orbit cannot represent. {@link LocalCommandRouter} has refused those
     * since alarms existed, and the semantic path must not quietly start accepting them and then
     * report success for an alarm set on the wrong day.
     */
    static boolean refusedByOrbit(String prompt, AssistantReply.Action action) {
        if (action == null) return true;
        if (!"SET_ALARM".equals(action.type)) return false;
        String q = LanguageNormalizer.canonical(prompt);
        return ALARM_NAMES_A_DAY.matcher(q).find();
    }

    // ---- what Orbit says --------------------------------------------------------------------------

    /**
     * The sentence Orbit says while the action runs.
     *
     * <p>Written by Orbit from the validated action, never by the model. What actually happened is
     * still reported afterwards by the executor's own result, so this claims an intention and the
     * action result claims the outcome.
     */
    static String speak(AssistantReply.Action action) {
        org.json.JSONObject p = action.params;
        switch (action.type) {
            case "FLASHLIGHT":
                return p.optBoolean("on", true)
                        ? "Turning on the flashlight." : "Turning off the flashlight.";
            case "SET_BRIGHTNESS":
                return "Setting brightness to " + p.optInt("percent", 50) + "%.";
            case "SET_VOLUME":
                return "Setting media volume to " + p.optInt("percent", 50) + "%.";
            case "SET_DND":
                return p.optBoolean("enabled", true)
                        ? "Turning on Do Not Disturb." : "Turning off Do Not Disturb.";
            case "SET_RINGER_MODE": {
                String mode = p.optString("mode", "normal");
                return "normal".equals(mode) ? "Turning the ringer back on."
                        : "vibrate".equals(mode) ? "Putting the phone on vibrate."
                        : "Silencing the phone.";
            }
            case "MEDIA_CONTROL": {
                switch (p.optString("command", "")) {
                    case "PAUSE": return "Pausing playback.";
                    case "PLAY": return "Resuming playback.";
                    case "NEXT": return "Skipping to the next track.";
                    case "PREVIOUS": return "Going back a track.";
                    default: return "Sending that to the player.";
                }
            }
            case "SET_TIMER": {
                int seconds = Math.max(1, p.optInt("seconds", 60));
                String label = p.optString("label", "");
                String spoken = "Setting a "
                        + RoutineActionCatalog.durationModifierLabel(seconds) + " timer";
                return label.isEmpty() || "Orbit timer".equals(label)
                        ? spoken + "." : spoken + " for " + label.toLowerCase(Locale.US) + ".";
            }
            case "SET_ALARM":
                return "Opening your Clock app with that alarm.";
            case "OPEN_APP":
                return "Opening " + p.optString("app", "that app") + ".";
            case "OPEN_SETTINGS":
                return "Opening Settings.";
            case "OPEN_INTERNET_PANEL":
                return "Opening your internet controls.";
            case "OPEN_BLUETOOTH_SETTINGS":
                return "Opening Bluetooth settings. Android will ask you to make the change there.";
            case "SET_BLUETOOTH":
                return p.optBoolean("enabled", false)
                        ? "Requesting Bluetooth on." : "Requesting Bluetooth off.";
            case "GO_HOME":
                return "Returning to the Home screen; the previous app will remain running.";
            case "OPEN_SETTINGS_PAGE":
                return "Opening " + p.optString("page", "phone") + " settings.";
            default:
                return "Working on it.";
        }
    }

    // ---- the prompt -------------------------------------------------------------------------------

    /**
     * The whole instruction the action model receives.
     *
     * <p>Three things and nothing else: the fixed schema, the device readings that let a relative
     * request ("a little dimmer") become an absolute one, and the user's sentence. There is no
     * conversation history, no screen content, no memory, and no attachment, which is both a
     * privacy property and the reason a 0.5B model can be reliable here at all.
     */
    static String buildPrompt(Context context, String userText) {
        StringBuilder p = new StringBuilder();
        p.append("You turn one phone request into JSON. Reply with JSON only.\n");
        p.append("Allowed actions:\n");
        p.append("{\"action\":\"FLASHLIGHT\",\"params\":{\"on\":true}}\n");
        p.append("{\"action\":\"SET_BRIGHTNESS\",\"params\":{\"percent\":0-100}}\n");
        p.append("{\"action\":\"SET_VOLUME\",\"params\":{\"percent\":0-100}}\n");
        p.append("{\"action\":\"SET_DND\",\"params\":{\"enabled\":true}}\n");
        p.append("{\"action\":\"SET_RINGER_MODE\",\"params\":{\"mode\":\"normal|vibrate|silent\"}}\n");
        p.append("{\"action\":\"MEDIA_CONTROL\",\"params\":{\"command\":\"PLAY|PAUSE|NEXT|PREVIOUS\"}}\n");
        p.append("{\"action\":\"SET_TIMER\",\"params\":{\"seconds\":1-86400,\"label\":\"short name\"}}\n");
        p.append("{\"action\":\"SET_ALARM\",\"params\":{\"hour\":0-23,\"minute\":0-59}}\n");
        p.append("{\"action\":\"OPEN_APP\",\"params\":{\"app\":\"app name\"}}\n");
        p.append("{\"action\":\"OPEN_SETTINGS\",\"params\":{\"page\":\"main|internet|bluetooth|display|sound|apps|notifications|location|battery|storage|date and time|security|privacy|accessibility|language|keyboard\"}}\n");
        p.append("{\"action\":\"SET_BLUETOOTH\",\"params\":{\"enabled\":true}}\n");
        p.append("{\"action\":\"GO_HOME\",\"params\":{}} // leave current app; does not force-stop it\n");
        p.append("Undo what Orbit just changed: {\"action\":\"UNDO_LAST\"}\n");
        p.append("Two or three requests in one sentence: {\"actions\":[{...},{...}]}\n");
        p.append("Anything else: {\"action\":\"NONE\"}\n");

        // Real readings, so "a bit quieter" resolves against the phone rather than against a guess.
        int brightness = DeviceActionExecutor.currentBrightnessPercent(context, -1);
        int volume = DeviceStatusReader.mediaVolumePercent(context);
        if (brightness >= 0) p.append("Current brightness: ").append(brightness).append("%\n");
        if (volume >= 0) p.append("Current media volume: ").append(volume).append("%\n");

        p.append("Examples:\n");
        p.append("Instruction: kill the torch\n{\"action\":\"FLASHLIGHT\",\"params\":{\"on\":false}}\n");
        p.append("Instruction: give me ten minutes for the pasta\n")
                .append("{\"action\":\"SET_TIMER\",\"params\":{\"seconds\":600,\"label\":\"Pasta\"}}\n");
        p.append("Instruction: pull up Spotify\n")
                .append("{\"action\":\"OPEN_APP\",\"params\":{\"app\":\"Spotify\"}}\n");
        p.append("Instruction: turn on dnd and dim the screen to 30\n")
                .append("{\"actions\":[{\"action\":\"SET_DND\",\"params\":{\"enabled\":true}},")
                .append("{\"action\":\"SET_BRIGHTNESS\",\"params\":{\"percent\":30}}]}\n");
        p.append("Instruction: actually put it back how it was\n{\"action\":\"UNDO_LAST\"}\n");
        p.append("Instruction: what is the capital of France\n{\"action\":\"NONE\"}\n");
        p.append("Instruction: ").append(limit(userText, 200)).append('\n');
        return p.toString();
    }

    private static String limit(String s, int max) {
        if (s == null) return "";
        String value = s.trim().replace('\n', ' ');
        return value.length() <= max ? value : value.substring(0, max);
    }

    // ---- app resolution ---------------------------------------------------------------------------

    /**
     * The gate between a generated app name and anything being launched.
     *
     * <p>Matches against the labels of apps that are actually installed and actually launchable, and
     * returns that app's own label. A generated package name, a component name, or an app that is
     * not on this phone resolves to nothing and the action is rejected, so a string from a model can
     * never become something Orbit starts.
     */
    static LocalActionSchema.AppResolver resolver(Context context) {
        return wanted -> {
            if (wanted == null) return null;
            String want = wanted.trim().toLowerCase(Locale.US);
            if (want.isEmpty()) return null;
            try {
                PackageManager pm = context.getPackageManager();
                Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> infos = pm.queryIntentActivities(launcher, 0);
                String partial = null;
                for (ResolveInfo info : infos) {
                    CharSequence raw = info.loadLabel(pm);
                    String label = raw == null ? "" : raw.toString().trim();
                    if (label.isEmpty()) continue;
                    String lower = label.toLowerCase(Locale.US);
                    if (lower.equals(want)) return label;
                    if (partial == null && (lower.contains(want) || want.contains(lower))) {
                        partial = label;
                    }
                }
                return partial;
            } catch (Exception e) {
                return null;
            }
        };
    }
}
