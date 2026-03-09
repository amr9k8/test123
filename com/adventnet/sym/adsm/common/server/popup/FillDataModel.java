package com.adventnet.sym.adsm.common.server.popup;

import com.adventnet.sym.adsm.common.server.popup.datamodel.DataModel;

public interface FillDataModel {
   void fillTableDataModel(PopupReqParams var1, DataModel var2);

   void fillTreeDataModel(PopupReqParams var1, DataModel var2);

   void fillAddRemoveDataModel(PopupReqParams var1, DataModel var2);
}
