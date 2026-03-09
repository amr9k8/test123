package com.manageengine.ads.fw.popup;

import com.manageengine.ads.fw.popup.datamodel.DataModel;
import com.manageengine.ads.fw.popup.datamodel.DropDownDataModel;
import com.manageengine.ads.fw.popup.datamodel.PopupAddRemoveDataModel;
import com.manageengine.ads.fw.popup.datamodel.PopupTableDataModel;
import com.manageengine.ads.fw.popup.datamodel.PopupTreeDataModel;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PopupManager {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static DataModel getDataModel(PopupReqParams popupReqParams) {
      DataModel iDataModel = null;

      try {
         Integer objectTypeId = popupReqParams.getObjectTypeId();
         String objectSelectionClassName = PopupSingleton.getInstance().getObjectTypeInfo(objectTypeId);
         FillDataModel iObjSelection = (FillDataModel)Class.forName(objectSelectionClassName.trim()).newInstance();
         Integer objViewModelId = popupReqParams.getViewModelId();
         Hashtable hash = PopupSingleton.getInstance().getObjectViewModelInfo(objViewModelId);
         String clsName = (String)hash.get("CLASS_NAME");
         iDataModel = (DataModel)Class.forName(clsName).newInstance();
         setDataModel(popupReqParams, iDataModel, iObjSelection);
      } catch (Exception var8) {
         out.log(Level.WARNING, "Exception occured at PopupManager.getDataModel " + var8.getMessage());
      }

      return iDataModel;
   }

   public static void setDataModel(PopupReqParams popupReqParams, DataModel iDataModel, FillDataModel iObjSelection) {
      if (iDataModel instanceof PopupTableDataModel) {
         iObjSelection.fillTableDataModel(popupReqParams, iDataModel);
      } else if (iDataModel instanceof PopupTreeDataModel) {
         iObjSelection.fillTreeDataModel(popupReqParams, iDataModel);
      } else if (iDataModel instanceof PopupAddRemoveDataModel) {
         iObjSelection.fillAddRemoveDataModel(popupReqParams, iDataModel);
      } else if (iDataModel instanceof DropDownDataModel) {
         iObjSelection.fillCustomDataModel(popupReqParams, iDataModel);
      }
   }
}
