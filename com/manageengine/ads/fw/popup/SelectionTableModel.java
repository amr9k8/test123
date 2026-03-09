package com.manageengine.ads.fw.popup;

import javax.swing.table.TableModel;
import org.json.JSONObject;

public interface SelectionTableModel extends TableModel {
   void setIsSingleOrMultiple(Integer var1);

   Integer getIsSingleOrMultiple();

   int getTotalResultCount();

   int getHeaderColumnCount();

   JSONObject getColFilter(int var1);
}
