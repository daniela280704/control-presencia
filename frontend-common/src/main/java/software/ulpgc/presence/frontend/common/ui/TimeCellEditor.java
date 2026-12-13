package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.table.TableCellEditor;
import java.awt.*;
import java.time.LocalTime;

/**
 * Editor de celda de JTable para seleccionar horas (HH:mm) mediante TimePickerField.
 */
public class TimeCellEditor extends AbstractCellEditor implements TableCellEditor {

    private final TimePickerField picker = new TimePickerField(LocalTime.of(8, 0), UiTheme.ACCENT_HORARIOS);

    @Override
    public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
        if (value != null) {
            picker.setTimeFromString(value.toString());
        }
        return picker;
    }

    @Override
    public Object getCellEditorValue() {
        return picker.getFormatted();
    }
}
