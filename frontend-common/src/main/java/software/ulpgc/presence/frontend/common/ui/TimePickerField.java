package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * Selector de hora basado en JSpinner (HH:mm o HH:mm:ss) que permite ajustar horas
 * y minutos con flechas o teclado garantizando siempre un formato válido.
 */
public class TimePickerField extends JPanel {

    private static final DateTimeFormatter FMT_HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FMT_HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final boolean includeSeconds;
    private final JSpinner spinner;
    private final List<Runnable> listeners = new ArrayList<>();

    public TimePickerField(LocalTime initialTime, boolean includeSeconds) {
        super(new BorderLayout());
        this.includeSeconds = includeSeconds;
        setOpaque(false);

        SpinnerDateModel model = new SpinnerDateModel(toDate(initialTime != null ? initialTime : LocalTime.of(8, 0)),
                null, null, Calendar.MINUTE);
        this.spinner = new JSpinner(model);
        JSpinner.DateEditor editor = new JSpinner.DateEditor(spinner, includeSeconds ? "HH:mm:ss" : "HH:mm");
        spinner.setEditor(editor);
        editor.getTextField().setFont(UiTheme.FONT_MONO);
        editor.getTextField().setColumns(includeSeconds ? 7 : 5);

        spinner.addChangeListener(e -> listeners.forEach(Runnable::run));
        add(spinner, BorderLayout.CENTER);
    }

    public LocalTime getTime() {
        try {
            spinner.commitEdit();
        } catch (Exception ignored) {
        }
        Date date = (Date) spinner.getValue();
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        return LocalTime.of(
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                includeSeconds ? cal.get(Calendar.SECOND) : 0
        );
    }

    public String getFormatted() {
        return getTime().format(includeSeconds ? FMT_HMS : FMT_HM);
    }

    public void setTime(LocalTime time) {
        LocalTime target = time != null ? time : LocalTime.of(8, 0);
        spinner.setValue(toDate(target));
    }

    public void setTimeFromString(String raw) {
        if (raw == null || raw.isBlank()) return;
        try {
            setTime(LocalTime.parse(raw.trim()));
        } catch (Exception ignored) {
        }
    }

    public void addChangeListener(Runnable listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        spinner.setEnabled(enabled);
    }

    private static Date toDate(LocalTime time) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, 2000);
        cal.set(Calendar.MONTH, Calendar.JANUARY);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, time.getHour());
        cal.set(Calendar.MINUTE, time.getMinute());
        cal.set(Calendar.SECOND, time.getSecond());
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }
}
