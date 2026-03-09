package com.manageengine.ads.fw.popup;

import com.manageengine.ads.fw.popup.datamodel.DataModel;

public interface FillDataModel {
   void fillTableDataModel(PopupReqParams var1, DataModel var2);

   void fillTreeDataModel(PopupReqParams var1, DataModel var2);

   void fillAddRemoveDataModel(PopupReqParams var1, DataModel var2);

   void fillCustomDataModel(PopupReqParams var1, DataModel var2);
}
