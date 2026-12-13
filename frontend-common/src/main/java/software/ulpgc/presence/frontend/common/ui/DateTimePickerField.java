package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Selector combinado de fecha (calendario emergente) + hora (panel visual de horas y minutos).
 */
public class DateTimePickerField extends JPanel {

    private static final DateTimeFormatter ISO_DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final DatePickerField datePicker;
    private final TimePickerField timePicker;

    public DateTimePickerField(LocalDateTime initial, Color accent) {
        super(new GridBagLayout());
        setOpaque(false);

        LocalDateTime base = initial != null ? initial.withSecond(0).withNano(0) : LocalDateTime.now().withSecond(0).withNano(0);
        this.datePicker = new DatePickerField(base.toLocalDate(), false, accent);
        this.timePicker = new TimePickerField(base.toLocalTime(), false, accent);

        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridy = 0;

        g.gridx = 0;
        g.weightx = 0.62;
        g.insets = new Insets(0, 0, 0, 6);
        add(datePicker, g);

        g.gridx = 1;
        g.weightx = 0.38;
        g.insets = new Insets(0, 0, 0, 0);
        add(timePicker, g);
    }

    public LocalDateTime getDateTime() {
        LocalDate d = datePicker.getDate() != null ? datePicker.getDate() : LocalDate.now();
        LocalTime t = timePicker.getTime();
        return LocalDateTime.of(d, t);
    }

    public LocalDate getDate() {
        return datePicker.getDate() != null ? datePicker.getDate() : LocalDate.now();
    }

    public String getIsoString() {
        return getDateTime().format(ISO_DT_FMT);
    }

    public void setDateTime(LocalDateTime dateTime) {
        if (dateTime == null) return;
        datePicker.setDate(dateTime.toLocalDate());
        timePicker.setTime(dateTime.toLocalTime());
    }

    public void addDateChangeListener(Runnable listener) {
        datePicker.addChangeListener(listener);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        datePicker.setEnabled(enabled);
        timePicker.setEnabled(enabled);
    }
}
