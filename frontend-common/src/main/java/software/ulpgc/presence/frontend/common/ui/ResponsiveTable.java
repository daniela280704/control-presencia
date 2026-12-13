package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.event.TableModelEvent;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;
import java.awt.*;
import java.awt.event.MouseEvent;

/**
 * JTable responsiva:
 * - Ajusta automáticamente el ancho de cada columna al contenido real para que códigos,
 *   nombres y tramos se lean completos sin truncarse.
 * - En ventanas anchas ocupa el 100% del viewport; en ventanas estrechas activa scroll horizontal.
 * - Muestra tooltip con el texto completo de cualquier celda al pasar el ratón por encima.
 */
public class ResponsiveTable extends JTable {

    private static final int HORIZONTAL_PADDING = 24;
    private static final int MIN_COL_WIDTH = 75;
    private static final int MAX_COL_WIDTH = 480;

    public ResponsiveTable(TableModel model) {
        super(model);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() != null && getPreferredSize().width < getParent().getWidth();
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        Point p = event.getPoint();
        int row = rowAtPoint(p);
        int col = columnAtPoint(p);
        if (row >= 0 && col >= 0) {
            Object value = getValueAt(row, col);
            if (value != null) {
                String text = value.toString().trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return super.getToolTipText(event);
    }

    @Override
    public void tableChanged(TableModelEvent e) {
        super.tableChanged(e);
        if (getColumnModel() != null && getColumnCount() > 0) {
            SwingUtilities.invokeLater(this::autoFitColumns);
        }
    }

    public void autoFitColumns() {
        if (getColumnCount() == 0) return;
        for (int colIdx = 0; colIdx < getColumnCount(); colIdx++) {
            TableColumn column = getColumnModel().getColumn(colIdx);
            int width = Math.max(MIN_COL_WIDTH, column.getMinWidth());

            TableCellRenderer headerRenderer = column.getHeaderRenderer();
            if (headerRenderer == null && getTableHeader() != null) {
                headerRenderer = getTableHeader().getDefaultRenderer();
            }
            if (headerRenderer != null) {
                Component headerComp = headerRenderer.getTableCellRendererComponent(
                        this, column.getHeaderValue(), false, false, -1, colIdx);
                width = Math.max(width, headerComp.getPreferredSize().width + HORIZONTAL_PADDING);
            }

            int rowsToScan = Math.min(getRowCount(), 80);
            for (int row = 0; row < rowsToScan; row++) {
                TableCellRenderer cellRenderer = getCellRenderer(row, colIdx);
                Component cellComp = prepareRenderer(cellRenderer, row, colIdx);
                width = Math.max(width, cellComp.getPreferredSize().width + HORIZONTAL_PADDING);
            }

            int clamped = Math.min(width, MAX_COL_WIDTH);
            column.setPreferredWidth(clamped);
        }
        revalidate();
    }
}
