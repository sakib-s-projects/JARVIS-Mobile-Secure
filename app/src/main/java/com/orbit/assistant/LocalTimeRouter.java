package com.orbit.assistant;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Pattern;

/** Answers basic date and time questions from the phone clock, without a provider or network. */
final class LocalTimeRouter {
    private static final Pattern TIME = Pattern.compile(
            "(?iu)(\\bwhat(?:'s| is) the time\\b|\\bwhat time is it\\b|\\bcurrent time\\b|\\btime now\\b|"
            + "^\\s*time\\s*[?!.]*$|কত\\s*বাজে|কয়টা\\s*বাজে|কয়টা\\s*বাজে|এখন\\s*কয়টা|এখন\\s*কয়টা|এখন\\s*সময়|এখন\\s*সময়|সময়\\s*কত|সময়\\s*কত)");
    private static final Pattern DATE = Pattern.compile(
            "(?iu)(\\bwhat(?:'s| is) (?:the )?date\\b|\\bwhat day is it\\b|\\btoday(?:'s)? date\\b|\\bdate today\\b|"
            + "আজ\\s*কত\\s*তারিখ|আজকের\\s*তারিখ|আজ\\s*কি\\s*বার|আজ\\s*কী\\s*বার|আজ\\s*তারিখ)");

    private LocalTimeRouter() {}

    /** Side-effect-free recognition for requests that can be answered from the phone clock. */
    static boolean canHandle(String raw) {
        if (raw == null) return false;
        String text = raw.trim();
        return !text.isEmpty() && (TIME.matcher(text).find() || DATE.matcher(text).find());
    }

    static AssistantReply tryHandle(Context context, String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty()) return null;
        Locale locale = new Locale("bn", "BD");
        Calendar now = Calendar.getInstance();
        if (TIME.matcher(text).find()) {
            String value = new SimpleDateFormat("h:mm a", locale).format(now.getTime());
            return new AssistantReply("এখন সময় " + value + "।");
        }
        if (DATE.matcher(text).find()) {
            String value = new SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(now.getTime());
            return new AssistantReply("আজ " + value + "।");
        }
        return null;
    }
}
