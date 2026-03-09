package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class WidgetEditHandler {
   public static WidgetEditHandler instance = null;
   private static final Logger LOGGER = Logger.getLogger(WidgetEditHandler.class.getName());

   public static WidgetEditHandler getInstance() {
      if (instance == null) {
         instance = new BaseWidgetEditHandler();
      }

      return instance;
   }

   public static WidgetEditHandler getInstance(String editHandler) {
      if (editHandler == null) {
         return getInstance();
      } else {
         try {
            Class<?> editHandlerClass = Class.forName(editHandler);

            try {
               return (WidgetEditHandler)editHandlerClass.getDeclaredMethod("getInstance").invoke(null);
            } catch (NoSuchMethodException var3) {
               return (WidgetEditHandler)editHandlerClass.newInstance();
            } catch (Exception var4) {
               LOGGER.log(Level.SEVERE, "Exception occured at WidgetEditHandler : ", (Throwable)var4);
            }
         } catch (InstantiationException | IllegalAccessException | ClassNotFoundException var5) {
            LOGGER.log(Level.SEVERE, "Exception occured at WidgetEditHandler : ", (Throwable)var5);
         }

         return getInstance();
      }
   }

   public static WidgetEditHandler getInstance(Long moduleId) {
      try {
         DataObject dataObject = CommonUtil.getPersistenceLite()
            .get("ADSLayoutModules", new Criteria(Column.getColumn("ADSLayoutModules", "MODULE_ID"), moduleId, 0));
         String editHandlerClass = (String)dataObject.getFirstValue("ADSLayoutModules", "EDIT_HANDLER");
         return getInstance(editHandlerClass);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured at WidgetEditHandler : ", (Throwable)var3);
         return getInstance();
      }
   }

   static JSONObject getEditWidgetDetails(Long containerId, ADSResourceBundle rb) throws Exception {
      JSONObject containerComponent = new LayoutBean().getContainerComponent(containerId);
      return getInstance(containerComponent.optString("EDIT_HANDLER", null)).getEditWidgetDetails(containerComponent, rb);
   }

   public abstract JSONObject getEditWidgetDetails(JSONObject var1, ADSResourceBundle var2) throws Exception;

   public abstract void updateComponent(JSONObject var1, JSONObject var2);
}
