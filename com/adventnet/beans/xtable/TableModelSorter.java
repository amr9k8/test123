package com.adventnet.beans.xtable;

import java.util.Locale;
import javax.swing.table.TableModel;

public interface TableModelSorter {
   TableModel sortView(TableModel var1, SortColumn[] var2, Locale var3);

   TableModel sortModel(TableModel var1, SortColumn[] var2, Locale var3);
}
