package software.ulpgc.presence.frontend.common.ui;

import javax.swing.*;
import javax.swing.table.TableModel;

/**
 * JTable responsiva: en ventanas anchas ocupa el 100% del ancho disponible,
 * y en ventanas estrechas preserva los anchos mínimos de columna activando
 * desplazamiento horizontal en lugar de aplastar el texto.
 */
public class ResponsiveTable extends JTable {

    public ResponsiveTable(TableModel model) {
        super(model);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getPreferredSize().width < getParent().getWidth();
    }
}
