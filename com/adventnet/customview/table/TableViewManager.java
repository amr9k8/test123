package com.adventnet.customview.table;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;

public class TableViewManager {
   private static TableModelCoreServiceProvider tableModelCoreServiceProvider = new TableModelCoreServiceProvider();

   private TableViewManager() {
   }

   public static ViewData getData(CustomViewRequest cvRequest) throws CustomViewException {
      return tableModelCoreServiceProvider.process(cvRequest);
   }
}
