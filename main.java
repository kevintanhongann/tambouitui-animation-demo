///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS dev.tamboui:tamboui-tui:0.3.0
//DEPS dev.tamboui:tamboui-jline3-backend:0.3.0

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.tamboui.buffer.Buffer;
import dev.tamboui.buffer.Cell;
import dev.tamboui.layout.Rect;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.terminal.Frame;
import dev.tamboui.tui.TuiConfig;
import dev.tamboui.tui.TuiRunner;
import dev.tamboui.tui.bindings.BindingSets;
import dev.tamboui.tui.event.Event;
import dev.tamboui.tui.event.KeyCode;
import dev.tamboui.tui.event.KeyEvent;
import dev.tamboui.tui.event.ResizeEvent;
import dev.tamboui.tui.event.TickEvent;

public class main {
    private static final int MIN_WIDTH = 90;
    private static final int MIN_HEIGHT = 28;
    private static final int PROMPT_HEIGHT = 3;
    private final AppModel model = new AppModel();
    private final LogoAnimator logo = new LogoAnimator();

    public static void main(String[] args) throws Exception {
        new main().run();
    }

    private void run() throws Exception {
        TuiConfig config = TuiConfig.builder()
                .tickRate(Duration.ofMillis(33))
                .bindings(BindingSets.standard())
                .build();

        try (TuiRunner tui = TuiRunner.create(config)) {
            tui.run(this::handleEvent, this::render);
        }
    }

    private boolean handleEvent(Event event, TuiRunner runner) {
        if (event instanceof KeyEvent key) {
            return handleKey(key, runner);
        }
        if (event instanceof TickEvent tick) {
            model.frame = tick.frameCount();
            return true;
        }
        return event instanceof ResizeEvent;
    }

    private boolean handleKey(KeyEvent key, TuiRunner runner) {
        if (key.isCtrlC()) {
            runner.quit();
            return false;
        }

        if (!model.popups.isEmpty()) {
            Popup popup = model.popups.peek();
            if (popup == Popup.HELP) {
                if (key.isCancel() || key.isChar('?') || isCtrlO(key)) {
                    model.popups.pop();
                    return true;
                }
            }
            if (popup == Popup.QUIT_CONFIRM) {
                if (key.isCharIgnoreCase('y')) {
                    runner.quit();
                    return false;
                }
                if (key.isCharIgnoreCase('n') || key.isCancel()) {
                    model.popups.pop();
                    return true;
                }
            }
            return true;
        }

        if (key.isChar('?') || isCtrlO(key)) {
            model.popups.push(Popup.HELP);
            return true;
        }
        if (key.isQuit()) {
            requestQuit(runner);
            return true;
        }
        if (key.isConfirm()) {
            submitPrompt(runner);
            return true;
        }
        if (key.isCancel()) {
            if (model.prompt.isEmpty()) {
                model.popups.push(Popup.QUIT_CONFIRM);
            } else {
                model.prompt.setLength(0);
                model.cursor = 0;
            }
            return true;
        }
        if (key.isLeft()) {
            model.cursor = Math.max(0, model.cursor - 1);
            return true;
        }
        if (key.isRight()) {
            model.cursor = Math.min(model.prompt.length(), model.cursor + 1);
            return true;
        }
        if (key.isHome()) {
            model.cursor = 0;
            return true;
        }
        if (key.isEnd()) {
            model.cursor = model.prompt.length();
            return true;
        }
        if (key.isDeleteBackward()) {
            if (model.cursor > 0) {
                model.prompt.deleteCharAt(model.cursor - 1);
                model.cursor--;
            }
            return true;
        }
        if (key.isDeleteForward()) {
            if (model.cursor < model.prompt.length()) {
                model.prompt.deleteCharAt(model.cursor);
            }
            return true;
        }
        if (key.code() == KeyCode.CHAR && key.string() != null && !key.hasCtrl() && !key.hasAlt()) {
            String text = key.string();
            if (!text.isBlank() || text.equals(" ")) {
                model.prompt.insert(model.cursor, text);
                model.cursor += text.length();
                return true;
            }
        }
        return false;
    }

    private static boolean isCtrlO(KeyEvent key) {
        return key.hasCtrl() && key.isCharIgnoreCase('o');
    }

    private void submitPrompt(TuiRunner runner) {
        String command = model.prompt.toString().trim();
        if (command.isEmpty()) {
            return;
        }
        model.messages.add(0, "> " + command);
        model.prompt.setLength(0);
        model.cursor = 0;

        switch (command.toLowerCase(Locale.ROOT)) {
            case "?", "help" -> model.popups.push(Popup.HELP);
            case "clear" -> model.messages.clear();
            case "theme", "theme tinted" -> {
                model.tintedBackground = true;
                model.messages.add(0, "Tinted purple background enabled.");
            }
            case "theme transparent" -> {
                model.tintedBackground = false;
                model.messages.add(0, "Transparent background mode enabled.");
            }
            case "logo slow" -> {
                model.logoStep = 1;
                model.messages.add(0, "Logo animation slowed.");
            }
            case "logo fast" -> {
                model.logoStep = 3;
                model.messages.add(0, "Logo animation accelerated.");
            }
            case "quit", "exit" -> requestQuit(runner);
            default -> model.messages.add(0, "Unknown command. Type help for shortcuts.");
        }
        while (model.messages.size() > 8) {
            model.messages.remove(model.messages.size() - 1);
        }
    }

    private void requestQuit(TuiRunner runner) {
        if (model.prompt.isEmpty() && model.messages.isEmpty()) {
            runner.quit();
        } else {
            model.popups.push(Popup.QUIT_CONFIRM);
        }
    }

    private void render(Frame frame) {
        Rect area = frame.area();
        Buffer buffer = frame.buffer();
        if (model.tintedBackground) {
            fill(area, buffer, " ", Style.EMPTY.bg(Theme.BG_PURPLE));
        }

        if (area.width() < MIN_WIDTH || area.height() < MIN_HEIGHT) {
            renderTooSmall(frame, area);
            return;
        }

        Rect body = new Rect(area.left(), area.top(), area.width(), area.height() - PROMPT_HEIGHT);
        Rect prompt = new Rect(area.left(), area.bottom() - PROMPT_HEIGHT, area.width(), PROMPT_HEIGHT);
        renderSplash(frame, body);
        renderPrompt(frame, prompt);
        if (!model.popups.isEmpty()) {
            renderPopup(frame, area, model.popups.peek());
        }
    }

    private void renderTooSmall(Frame frame, Rect area) {
        Buffer buffer = frame.buffer();
        String message = "Terminal too small: need at least " + MIN_WIDTH + "x" + MIN_HEIGHT
                + "; current " + area.width() + "x" + area.height() + ". Ctrl-C quits.";
        int x = centeredX(area, message.length());
        int y = area.top() + area.height() / 2;
        buffer.setString(x, y, message, Style.EMPTY.fg(Theme.WARNING).bold());
    }

    private void renderSplash(Frame frame, Rect body) {
        Buffer buffer = frame.buffer();
        int logoWidth = Math.min(66, Math.max(42, body.width() / 2));
        int logoHeight = Math.min(24, Math.max(16, body.height() - 8));
        int textWidth = 34;
        int gap = 4;
        int totalWidth = logoWidth + gap + textWidth;
        int x = body.left() + Math.max(0, (body.width() - totalWidth) / 2);
        int y = body.top() + Math.max(1, (body.height() - logoHeight) / 2);
        Rect logoRect = new Rect(x, y, logoWidth, logoHeight);
        Rect textRect = new Rect(x + logoWidth + gap, y + Math.max(0, logoHeight / 2 - 5), textWidth, 10);

        logo.render(buffer, logoRect, (int) (model.frame * model.logoStep));
        renderWelcomeText(buffer, textRect);
        renderMessageLog(buffer, body);
    }

    private void renderWelcomeText(Buffer buffer, Rect textRect) {
        int y = textRect.top();
        buffer.setString(textRect.left(), y++, "Welcome to Rebels TUI", Style.EMPTY.fg(Theme.TEXT_PRIMARY).bold());
        y++;
        buffer.setString(textRect.left(), y++, "Ctrl+O for help", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
        buffer.setString(textRect.left(), y++, "? for shortcuts", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
        y++;
        buffer.setString(textRect.left(), y++, "Commands:", Style.EMPTY.fg(Theme.TEXT_DIM));
        buffer.setString(textRect.left(), y++, "help  clear  theme", Style.EMPTY.fg(Theme.TEXT_SECONDARY).dim());
        buffer.setString(textRect.left(), y, "logo slow/fast  quit", Style.EMPTY.fg(Theme.TEXT_SECONDARY).dim());
    }

    private void renderMessageLog(Buffer buffer, Rect body) {
        if (model.messages.isEmpty()) {
            return;
        }
        int maxWidth = Math.min(76, body.width() - 8);
        int x = body.left() + Math.max(2, (body.width() - maxWidth) / 2);
        int y = body.bottom() - 2 - Math.min(model.messages.size(), 4);
        int count = Math.min(model.messages.size(), 4);
        for (int i = count - 1; i >= 0; i--) {
            String line = ellipsize(model.messages.get(i), maxWidth);
            buffer.setString(x, y++, line, Style.EMPTY.fg(i == 0 ? Theme.TEXT_SECONDARY : Theme.TEXT_DIM));
        }
    }

    private void renderPrompt(Frame frame, Rect area) {
        Buffer buffer = frame.buffer();
        int left = area.left() + 1;
        int right = area.right() - 2;
        int top = area.top();
        int middle = area.top() + 1;
        int bottom = area.top() + 2;
        Style border = Style.EMPTY.fg(Theme.BORDER);
        Style active = Style.EMPTY.fg(Theme.BORDER_ACTIVE).bold();

        drawHorizontal(buffer, left, right, top, '─', border);
        drawHorizontal(buffer, left, right, bottom, '─', border);
        buffer.setString(left, top, "╭", border);
        buffer.setString(right, top, "╮", border);
        buffer.setString(left, middle, "│", border);
        buffer.setString(right, middle, "│", border);
        buffer.setString(left, bottom, "╰", border);
        buffer.setString(right, bottom, "╯", border);

        writeRightLabel(buffer, top, right, " deep ", active);
        writeRightLabel(buffer, bottom, right, " " + shortPath() + " ", Style.EMPTY.fg(Theme.TEXT_DIM));

        int inputLeft = left + 2;
        int inputRight = right - 2;
        buffer.setString(inputLeft, middle, ">", Style.EMPTY.fg(Theme.TEXT_PRIMARY).bold());
        int textLeft = inputLeft + 2;
        int capacity = Math.max(1, inputRight - textLeft);
        String text = model.prompt.toString();
        int scroll = Math.max(0, model.cursor - capacity + 1);
        String visible = text.substring(Math.min(scroll, text.length()), Math.min(text.length(), scroll + capacity));
        buffer.setString(textLeft, middle, padRight(visible, capacity), Style.EMPTY.fg(Theme.TEXT_SECONDARY));
        int cursorX = textLeft + Math.max(0, model.cursor - scroll);
        if (cursorX < inputRight) {
            String symbol = model.cursor < text.length() ? text.substring(model.cursor, model.cursor + 1) : " ";
            buffer.setString(cursorX, middle, symbol, Style.EMPTY.fg(Theme.BG_PURPLE_DARK).bg(Theme.BORDER_ACTIVE));
        }
        frame.setCursorPosition(cursorX, middle);
    }

    private void renderPopup(Frame frame, Rect area, Popup popup) {
        Buffer buffer = frame.buffer();
        Rect rect = centeredRect(area, popup == Popup.HELP ? 58 : 48, popup == Popup.HELP ? 13 : 7);
        fill(rect, buffer, " ", Style.EMPTY.bg(Theme.BG_PURPLE_DARK));
        drawBox(buffer, rect, Style.EMPTY.fg(Theme.BORDER_ACTIVE).bold());
        if (popup == Popup.HELP) {
            int x = rect.left() + 3;
            int y = rect.top() + 2;
            buffer.setString(x, y++, "Rebels TUI shortcuts", Style.EMPTY.fg(Theme.TEXT_PRIMARY).bold());
            y++;
            buffer.setString(x, y++, "Ctrl+O / ?       Toggle this help", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
            buffer.setString(x, y++, "Enter            Submit prompt command", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
            buffer.setString(x, y++, "Esc              Clear prompt or quit confirm", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
            buffer.setString(x, y++, "theme            Enable tinted purple background", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
            buffer.setString(x, y++, "theme transparent Disable background fill", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
            buffer.setString(x, y++, "clear            Clear command log", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
            buffer.setString(x, y, "quit             Exit cleanly", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
        } else {
            int x = rect.left() + 3;
            int y = rect.top() + 2;
            buffer.setString(x, y++, "Quit Rebels TUI?", Style.EMPTY.fg(Theme.WARNING).bold());
            y++;
            buffer.setString(x, y, "Press y to quit, n or Esc to return.", Style.EMPTY.fg(Theme.TEXT_SECONDARY));
        }
    }

    private static void drawBox(Buffer buffer, Rect rect, Style style) {
        int left = rect.left();
        int right = rect.right() - 1;
        int top = rect.top();
        int bottom = rect.bottom() - 1;
        drawHorizontal(buffer, left, right, top, '─', style);
        drawHorizontal(buffer, left, right, bottom, '─', style);
        for (int y = top + 1; y < bottom; y++) {
            buffer.setString(left, y, "│", style);
            buffer.setString(right, y, "│", style);
        }
        buffer.setString(left, top, "╭", style);
        buffer.setString(right, top, "╮", style);
        buffer.setString(left, bottom, "╰", style);
        buffer.setString(right, bottom, "╯", style);
    }

    private static void drawHorizontal(Buffer buffer, int left, int right, int y, char ch, Style style) {
        for (int x = left + 1; x < right; x++) {
            buffer.setString(x, y, String.valueOf(ch), style);
        }
    }

    private static void writeRightLabel(Buffer buffer, int y, int right, String label, Style style) {
        buffer.setString(Math.max(0, right - label.length() - 1), y, label, style);
    }

    private static void fill(Rect rect, Buffer buffer, String symbol, Style style) {
        Cell cell = new Cell(symbol, style);
        for (int y = rect.top(); y < rect.bottom(); y++) {
            for (int x = rect.left(); x < rect.right(); x++) {
                buffer.set(x, y, cell);
            }
        }
    }

    private static Rect centeredRect(Rect area, int width, int height) {
        int w = Math.min(width, area.width() - 4);
        int h = Math.min(height, area.height() - 4);
        return new Rect(area.left() + Math.max(2, (area.width() - w) / 2),
                area.top() + Math.max(2, (area.height() - h) / 2), w, h);
    }

    private static int centeredX(Rect area, int width) {
        return area.left() + Math.max(0, (area.width() - width) / 2);
    }

    private static String padRight(String text, int width) {
        if (text.length() >= width) {
            return text;
        }
        return text + " ".repeat(width - text.length());
    }

    private static String ellipsize(String text, int width) {
        if (text.length() <= width) {
            return text;
        }
        return text.substring(0, Math.max(0, width - 1)) + "…";
    }

    private static String shortPath() {
        String cwd = Path.of("").toAbsolutePath().normalize().toString();
        String home = System.getProperty("user.home");
        if (cwd.equals(home)) {
            return "~";
        }
        if (cwd.startsWith(home + "/")) {
            return "~" + cwd.substring(home.length());
        }
        return cwd;
    }

    private enum Popup {
        HELP,
        QUIT_CONFIRM
    }

    private static final class AppModel {
        long frame;
        int logoStep = 2;
        int cursor;
        boolean tintedBackground;
        final StringBuilder prompt = new StringBuilder();
        final List<String> messages = new ArrayList<>();
        final Deque<Popup> popups = new ArrayDeque<>();
    }

    private static final class Theme {
        static final Color BG_PURPLE = Color.hex("#2A0622");
        static final Color BG_PURPLE_DARK = Color.hex("#180215");
        static final Color LOGO_MINT = Color.hex("#66FFB2");
        static final Color LOGO_TEAL = Color.hex("#35D8C8");
        static final Color LOGO_CYAN = Color.hex("#22B8FF");
        static final Color LOGO_BLUE = Color.hex("#293BFF");
        static final Color TEXT_PRIMARY = Color.hex("#62FFB3");
        static final Color TEXT_SECONDARY = Color.hex("#D7BBD7");
        static final Color TEXT_DIM = Color.hex("#7A5D76");
        static final Color BORDER = Color.hex("#D8B8DD");
        static final Color BORDER_ACTIVE = Color.hex("#7AFBD3");
        static final Color WARNING = Color.hex("#FFD166");
    }

    private static final class LogoAnimator {
        private static final int FRAME_COUNT = 120;
        private final Map<String, List<List<LogoPoint>>> cache = new HashMap<>();
        private final List<Point3> points = spherePoints();

        void render(Buffer buffer, Rect rect, int frame) {
            String key = rect.width() + "x" + rect.height();
            List<List<LogoPoint>> frames = cache.computeIfAbsent(key, ignored -> buildFrames(rect.width(), rect.height()));
            for (LogoPoint point : frames.get(Math.floorMod(frame, frames.size()))) {
                int x = rect.left() + point.x;
                int y = rect.top() + point.y;
                if (x >= rect.left() && x < rect.right() && y >= rect.top() && y < rect.bottom()) {
                    buffer.setString(x, y, point.symbol, Style.EMPTY.fg(point.color));
                }
            }
        }

        private List<List<LogoPoint>> buildFrames(int width, int height) {
            List<List<LogoPoint>> frames = new ArrayList<>(FRAME_COUNT);
            double rx = width * 0.44;
            double ry = height * 0.46;
            double cx = width * 0.50;
            double cy = height * 0.50;
            for (int frame = 0; frame < FRAME_COUNT; frame++) {
                double angle = frame * (Math.PI * 2.0 / FRAME_COUNT);
                double tilt = Math.sin(angle) * 0.16;
                List<LogoPoint> projected = new ArrayList<>();
                for (Point3 p : points) {
                    Point3 rotated = rotateX(rotateY(p, angle), tilt);
                    double perspective = 0.72 + (rotated.z + 1.0) * 0.16;
                    int x = (int) Math.round(cx + rotated.x * rx * perspective);
                    int y = (int) Math.round(cy + rotated.y * ry);
                    if (x < 0 || x >= width || y < 0 || y >= height) {
                        continue;
                    }
                    double depth = clamp((rotated.z + 1.0) / 2.0);
                    double vertical = clamp(1.0 - (double) y / Math.max(1, height - 1));
                    double brightness = clamp(depth * 0.65 + vertical * 0.35);
                    String symbol = depth > 0.76 ? "*" : depth > 0.55 ? "•" : depth > 0.35 ? "·" : ".";
                    projected.add(new LogoPoint(x, y, rotated.z, symbol, logoColor(brightness)));
                }
                projected.sort(Comparator.comparingDouble(LogoPoint::z));
                frames.add(projected);
            }
            return frames;
        }

        private static List<Point3> spherePoints() {
            List<Point3> result = new ArrayList<>();
            int count = 420;
            double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));
            for (int i = 0; i < count; i++) {
                double y = 1.0 - (i / (double) (count - 1)) * 2.0;
                double radius = Math.sqrt(1.0 - y * y);
                double theta = goldenAngle * i;
                double x = Math.cos(theta) * radius;
                double z = Math.sin(theta) * radius;
                result.add(new Point3(x, y, z));
            }
            return result;
        }

        private static Point3 rotateY(Point3 point, double angle) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            return new Point3(point.x * cos + point.z * sin, point.y, -point.x * sin + point.z * cos);
        }

        private static Point3 rotateX(Point3 point, double angle) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            return new Point3(point.x, point.y * cos - point.z * sin, point.y * sin + point.z * cos);
        }

        private static Color logoColor(double value) {
            if (value > 0.72) {
                return Theme.LOGO_MINT;
            }
            if (value > 0.52) {
                return Theme.LOGO_TEAL;
            }
            if (value > 0.32) {
                return Theme.LOGO_CYAN;
            }
            return Theme.LOGO_BLUE;
        }

        private static double clamp(double value) {
            return Math.max(0.0, Math.min(1.0, value));
        }
    }

    private record Point3(double x, double y, double z) {
    }

    private record LogoPoint(int x, int y, double z, String symbol, Color color) {
    }
}
