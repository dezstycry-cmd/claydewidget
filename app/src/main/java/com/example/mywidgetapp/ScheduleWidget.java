package com.example.mywidgetapp;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ScheduleWidget extends AppWidgetProvider {

    public static final String ACTION_PREV = "com.example.mywidgetapp.PREV_DAY";
    public static final String ACTION_NEXT = "com.example.mywidgetapp.NEXT_DAY";
    public static final String ACTION_TODAY = "com.example.mywidgetapp.TODAY";

    private static final String PREFS = "widget_prefs";
    private static final String KEY_OFFSET = "day_offset";

    private static final int LESSON_MIN = 45;

    private static final int PINK = 0xFFFF2D55;
    private static final int PINK_DIM = 0xB3FF2D55;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFF8E8E93;
    private static final int PAST = 0xFF5A5A60;

    private static final int[] ROW_IDS = {
            R.id.tvL1, R.id.tvL2, R.id.tvL3, R.id.tvL4,
            R.id.tvL5, R.id.tvL6, R.id.tvL7, R.id.tvL8};

    // ───────────────────────── РАСПИСАНИЕ ─────────────────────────
    // Формат строки: "номер. ЧЧ:ММ Предмет (кабинет)"
    private static final String MON =
            "1. 8:30 Разговоры о важном (301А)\n2. 9:25 Технология (А)\n3. 10:20 Технология (А)\n"
            + "4. 11:15 История (326Б)\n5. 12:15 Алгебра (301А)\n6. 13:15 Физ. практикум (111А)\n"
            + "7. 14:15 Русский язык (319Б)\n8. 15:10 Логика и алгоритмы (110А)";
    private static final String TUE =
            "1. 8:30 Русский язык (319Б)\n2. 9:25 Информатика (110А)\n3. 10:20 Английский язык (210Б)\n"
            + "4. 11:15 Физика (111А)\n5. 12:15 Физика (111А)\n6. 13:15 Алгебра (301А)\n7. 14:15 Алгебра (301А)";
    private static final String WED =
            "1. 8:30 Русский язык (319Б)\n2. 9:25 Вероятность и статистика (301А)\n3. 10:20 Геометрия (316Б)\n"
            + "4. 11:15 Биология (420Б)\n5. 12:15 Алгебра (301А)\n6. 13:15 Литература (319Б)\n"
            + "7. 14:15 Множества и операции (301А)\n8. 15:10 Доп. Геометрия (316Б)";
    private static final String THU =
            "1. 8:30 Английский язык (210Б)\n2. 9:25 География (120Б)\n3. 10:20 История (326Б)\n"
            + "4. 11:15 Литература (319Б)\n5. 12:15 Физика (111А)\n6. 13:15 Русский язык (319Б)\n"
            + "7. 14:15 Доп. Алгебра (301А)\n8. 15:10 Россия - мои горизонты (301А)";
    private static final String FRI =
            "1. 8:30 Геометрия (316Б)\n2. 9:25 Физкультура (С2)\n3. 10:20 География (120Б)\n"
            + "4. 11:15 Английский язык (210Б)\n5. 12:15 История (326Б)\n6. 13:15 Геометрия (316Б)";

    private static String rawFor(int dow) {
        switch (dow) {
            case Calendar.MONDAY: return MON;
            case Calendar.TUESDAY: return TUE;
            case Calendar.WEDNESDAY: return WED;
            case Calendar.THURSDAY: return THU;
            case Calendar.FRIDAY: return FRI;
            default: return null; // суббота / воскресенье
        }
    }

    // Короткие названия, как на картинке (Рус.яз, Матем., Истор. ...)
    private static String shortName(String full) {
        String[][] map = {
                {"Разговоры о важном", "Разговоры"},
                {"Россия - мои горизонты", "Мои горизонты"},
                {"Вероятность и статистика", "Вер. и стат."},
                {"Множества и операции", "Множества"},
                {"Логика и алгоритмы", "Логика"},
                {"Английский язык", "Ин.яз"},
                {"Русский язык", "Рус.яз"},
                {"Литература", "Лит-ра"},
                {"География", "Геогр."},
                {"История", "Истор."},
                {"Информатика", "Информ."},
                {"Технология", "Технол."},
                {"Физкультура", "Физ-ра"},
                {"Физ. практикум", "Физ.практ."},
                {"Биология", "Биол."},
                {"Доп. Алгебра", "Доп.алгебра"},
                {"Доп. Геометрия", "Доп.геом."},
                {"Геометрия", "Геом."}
        };
        for (String[] p : map) if (p[0].equals(full)) return p[1];
        return full;
    }

    private static int iconFor(String full) {
        String s = full.toLowerCase(Locale.ROOT);
        if (s.contains("физкульт")) return R.drawable.ic_generic;
        if (s.contains("литер") || s.contains("русск") || s.contains("разгов")) return R.drawable.ic_book;
        if (s.contains("истор") || s.contains("общест")) return R.drawable.ic_columns;
        if (s.contains("алгебр") || s.contains("геомет") || s.contains("матем") || s.contains("вероят")
                || s.contains("множ") || s.contains("логик") || s.contains("информ")) return R.drawable.ic_calc;
        if (s.contains("англ") || s.contains("геогр") || s.contains("горизонт")) return R.drawable.ic_globe;
        if (s.contains("физ") || s.contains("биол") || s.contains("хим")) return R.drawable.ic_flask;
        return R.drawable.ic_generic;
    }

    private static class Lesson {
        int n, start;
        String full, room;

        int end() { return start + LESSON_MIN; }
        String shortName() { return ScheduleWidget.shortName(full); }
    }

    private static List<Lesson> parse(String raw) {
        List<Lesson> out = new ArrayList<>();
        if (raw == null) return out;
        Pattern p = Pattern.compile("(\\d+)\\.\\s+(\\d+):(\\d+)\\s+(.+?)\\s+\\((.+)\\)");
        for (String line : raw.split("\n")) {
            Matcher m = p.matcher(line.trim());
            if (!m.matches()) continue;
            Lesson l = new Lesson();
            l.n = Integer.parseInt(m.group(1));
            l.start = Integer.parseInt(m.group(2)) * 60 + Integer.parseInt(m.group(3));
            l.full = m.group(4);
            l.room = m.group(5);
            out.add(l);
        }
        return out;
    }

    // ───────────────────────── ЖИЗНЕННЫЙ ЦИКЛ ─────────────────────────

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) updateWidget(ctx, mgr, id);
        scheduleNextTick(ctx);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent.getAction();
        if (ACTION_PREV.equals(a) || ACTION_NEXT.equals(a) || ACTION_TODAY.equals(a)) {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            int off = sp.getInt(KEY_OFFSET, 0);
            if (ACTION_PREV.equals(a)) off--;
            else if (ACTION_NEXT.equals(a)) off++;
            else off = 0;
            sp.edit().putInt(KEY_OFFSET, off).apply();
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ScheduleWidget.class));
            for (int id : ids) updateWidget(ctx, mgr, id);
            return;
        }
        super.onReceive(ctx, intent);
    }

    @Override
    public void onDisabled(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tickIntent(ctx));
    }

    // Будим виджет раз в минуту, чтобы кольцо и «осталось N минут» были живыми
    private static PendingIntent tickIntent(Context ctx) {
        Intent i = new Intent(ctx, ScheduleWidget.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,
                mgr.getAppWidgetIds(new ComponentName(ctx, ScheduleWidget.class)));
        return PendingIntent.getBroadcast(ctx, 100, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleNextTick(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long now = System.currentTimeMillis();
        long next = (now / 60000L + 1) * 60000L;
        am.setAndAllowWhileIdle(AlarmManager.RTC, next, tickIntent(ctx));
    }

    private static PendingIntent actionIntent(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, ScheduleWidget.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // ───────────────────────── РИСОВАНИЕ ─────────────────────────

    private void updateWidget(Context ctx, AppWidgetManager mgr, int widgetId) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int offset = sp.getInt(KEY_OFFSET, 0);

        Calendar cal = Calendar.getInstance();
        int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        cal.add(Calendar.DAY_OF_YEAR, offset);
        List<Lesson> lessons = parse(rawFor(cal.get(Calendar.DAY_OF_WEEK)));
        boolean today = offset == 0;

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_hello);
        rv.setOnClickPendingIntent(R.id.btnPrev, actionIntent(ctx, ACTION_PREV, 1));
        rv.setOnClickPendingIntent(R.id.btnNext, actionIntent(ctx, ACTION_NEXT, 2));
        rv.setOnClickPendingIntent(R.id.btnToday, actionIntent(ctx, ACTION_TODAY, 3));

        String dayLabel = today ? "СЕГОДНЯ"
                : new SimpleDateFormat("EEE, d MMM", new Locale("ru")).format(cal.getTime()).toUpperCase(new Locale("ru"));
        rv.setTextViewText(R.id.btnToday, dayLabel);
        rv.setTextColor(R.id.btnToday, today ? GRAY : PINK);

        // Текущий / следующий урок
        int cur = -1, nxt = -1;
        if (today) {
            for (int i = 0; i < lessons.size(); i++) {
                Lesson l = lessons.get(i);
                if (nowMin >= l.start && nowMin < l.end()) cur = i;
                if (nxt == -1 && l.start > nowMin) nxt = i;
            }
        }

        // Левая часть
        String title;
        int icon;
        SpannableStringBuilder meta = new SpannableStringBuilder();
        SpannableStringBuilder nextLine = new SpannableStringBuilder();
        String nextLabel = "Далее:";
        boolean showRing = true;
        int ringNumber = 0;
        float ringProgress = 0f;

        if (lessons.isEmpty()) {
            title = "Выходной";
            icon = R.drawable.ic_generic;
            append(meta, new SimpleDateFormat("EEEE", new Locale("ru")).format(cal.getTime()), GRAY, false);
            nextLabel = "";
            append(nextLine, "Отдыхай 😎", WHITE, true);
            showRing = false;
        } else if (!today) {
            Lesson first = lessons.get(0), last = lessons.get(lessons.size() - 1);
            title = lessons.size() + " " + plural(lessons.size());
            icon = R.drawable.ic_calc;
            append(meta, new SimpleDateFormat("EEEE", new Locale("ru")).format(cal.getTime()), GRAY, false);
            nextLabel = "Время:";
            append(nextLine, fmt(first.start) + " – " + fmt(last.end()), WHITE, true);
            ringNumber = lessons.size();
            ringProgress = 0f;
        } else if (cur >= 0) {
            Lesson l = lessons.get(cur);
            title = l.shortName();
            icon = iconFor(l.full);
            append(meta, "каб. " + l.room + "  ", GRAY, false);
            append(meta, "УРОК " + l.n, PINK, true);
            ringNumber = Math.max(0, l.end() - nowMin);
            ringProgress = (nowMin - l.start) / (float) LESSON_MIN;
            if (cur + 1 < lessons.size()) {
                Lesson n = lessons.get(cur + 1);
                icon = iconFor(l.full);
                append(nextLine, n.shortName() + " (" + n.room + ")", WHITE, true);
            } else {
                nextLabel = "";
                append(nextLine, "Последний урок", WHITE, true);
            }
        } else if (nxt >= 0) {
            Lesson n = lessons.get(nxt);
            boolean beforeAll = nxt == 0;
            title = beforeAll ? "Скоро уроки" : "Перемена";
            icon = R.drawable.ic_generic;
            append(meta, "каб. " + n.room + "  ", GRAY, false);
            append(meta, "УРОК " + n.n, PINK, true);
            ringNumber = Math.max(0, n.start - nowMin);
            int prevEnd = beforeAll ? n.start - 30 : lessons.get(nxt - 1).end();
            int span = Math.max(1, n.start - prevEnd);
            ringProgress = (nowMin - prevEnd) / (float) span;
            append(nextLine, n.shortName() + " (" + n.room + ")", WHITE, true);
        } else {
            title = "Уроки всё";
            icon = R.drawable.ic_generic;
            append(meta, "На сегодня", GRAY, false);
            showRing = false;
            nextLabel = "Завтра:";
            append(nextLine, "до встречи 👋", WHITE, true);
        }

        rv.setTextViewText(R.id.tvTitle, title);
        rv.setImageViewResource(R.id.imgIcon, icon);
        rv.setTextViewText(R.id.tvMeta, meta);
        rv.setTextViewText(R.id.tvNextLabel, nextLabel);
        rv.setTextViewText(R.id.tvNext, nextLine);
        rv.setViewVisibility(R.id.tvNextLabel, nextLabel.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);

        if (showRing) {
            rv.setViewVisibility(R.id.imgRing, android.view.View.VISIBLE);
            rv.setImageViewBitmap(R.id.imgRing, ring(ctx, ringNumber, ringProgress));
        } else {
            rv.setViewVisibility(R.id.imgRing, android.view.View.GONE);
        }

        // Правая часть: список
        for (int i = 0; i < ROW_IDS.length; i++) {
            if (i >= lessons.size()) {
                rv.setViewVisibility(ROW_IDS[i], android.view.View.GONE);
                continue;
            }
            Lesson l = lessons.get(i);
            boolean isPast = today && nowMin >= l.end();
            boolean isCur = i == cur;
            int nameColor = isCur ? PINK : (isPast ? PAST : WHITE);
            int roomColor = isCur ? PINK_DIM : (isPast ? PAST : GRAY);
            int numColor = isCur ? PINK : (isPast ? PAST : GRAY);

            SpannableStringBuilder sb = new SpannableStringBuilder();
            append(sb, l.n + ".  ", numColor, isCur);
            append(sb, l.shortName(), nameColor, !isPast);
            append(sb, " (" + l.room + ")", roomColor, false);
            rv.setViewVisibility(ROW_IDS[i], android.view.View.VISIBLE);
            rv.setTextViewText(ROW_IDS[i], sb);
        }

        mgr.updateAppWidget(widgetId, rv);
    }

    private static void append(SpannableStringBuilder sb, String text, int color, boolean bold) {
        int s = sb.length();
        sb.append(text);
        sb.setSpan(new ForegroundColorSpan(color), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) sb.setSpan(new StyleSpan(Typeface.BOLD), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String fmt(int min) {
        return (min / 60) + ":" + String.format(Locale.ROOT, "%02d", min % 60);
    }

    private static String plural(int n) {
        int m10 = n % 10, m100 = n % 100;
        if (m10 == 1 && m100 != 11) return "урок";
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return "урока";
        return "уроков";
    }

    // Кольцо прогресса с числом в центре (как на картинке)
    private static Bitmap ring(Context ctx, int number, float progress) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int size = Math.round(52 * d * 2); // x2 для чёткости
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float stroke = size * 0.11f;
        RectF r = new RectF(stroke / 2f, stroke / 2f, size - stroke / 2f, size - stroke / 2f);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0x40FF2D55);
        c.drawOval(r, p);

        float pr = Math.max(0f, Math.min(1f, progress));
        if (pr > 0f) {
            p.setColor(PINK);
            c.drawArc(r, -90f, 360f * pr, false, p);
        }

        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(WHITE);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextSize(size * 0.36f);
        float y = size / 2f - (t.descent() + t.ascent()) / 2f;
        c.drawText(String.valueOf(number), size / 2f, y, t);
        return bmp;
    }
}
