package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.layout.customization.WidgetOptions;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ContainerOptions implements LayoutConstants {
   private static final LayoutAdapter LAYOUT_ADAPTER_IMPL;
   private static final Logger LOGGER = Logger.getLogger(ContainerOptions.class.getName());

   public JSONObject getDataModel(Long conId) {
      JSONObject optionDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsType", "CONTAINER_ID"), conId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSContainerVsType", c);
         JSONObject typeDataModel = new JSONObject();
         Long priority = 1L;
         Iterator<Row> it = dO.getRows("ADSContainerVsType");

         while (it.hasNext()) {
            JSONObject type = new JSONObject();
            Row typeRow = it.next();

            for (String col : typeRow.getColumns()) {
               type.put(col, typeRow.get(col));
            }

            Long var16 = priority;
            priority = priority + 1L;
            typeDataModel.put(type.optString("PRIORITY_ID", String.valueOf(var16)), type);
         }

         JSONObject durationDataModel = WidgetOptions.getAvailableDurations(conId);
         JSONObject additionalContainerOptions = LAYOUT_ADAPTER_IMPL.getContainerOptions(conId);
         optionDataModel.put("TYPE", typeDataModel);
         optionDataModel.put("DURATION", durationDataModel);
         optionDataModel.put("ADDITIONAL_OPTIONS", additionalContainerOptions);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured at ContainerOptions : ", (Throwable)var13);
      }

      return optionDataModel;
   }

   public JSONObject getDataModelWithHiddenOptions(Long conId) {
      JSONObject optionDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSContainerVsType", "CONTAINER_ID"), conId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSContainerVsType", c);
         JSONObject typeDataModel = new JSONObject();
         Iterator<Row> it = dO.getRows("ADSContainerVsType");

         while (it.hasNext()) {
            JSONObject type = new JSONObject();
            Row typeRow = it.next();

            for (String col : typeRow.getColumns()) {
               type.put(col, typeRow.get(col));
            }

            typeDataModel.put(type.optString("PRIORITY_ID"), type);
         }

         c = new Criteria(Column.getColumn("ADSContainerVsDuration", "CONTAINER_ID"), conId, 0);
         dO = CommonUtil.getPersistence().get("ADSContainerVsDuration", c);
         JSONObject durationDataModel = new JSONObject();
         Iterator<Row> itx = dO.getRows("ADSContainerVsDuration");

         while (itx.hasNext()) {
            JSONObject duration = new JSONObject();
            Row durationRow = itx.next();

            for (String col : durationRow.getColumns()) {
               duration.put(col, durationRow.get(col));
            }

            durationDataModel.put(duration.optString("PRIORITY_ID"), duration);
         }

         optionDataModel.put("TYPE", typeDataModel);
         optionDataModel.put("DURATION", durationDataModel);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured at ContainerOptions : ", (Throwable)var13);
      }

      return optionDataModel;
   }

   static {
      LayoutAdapter customLayoutAdapter = null;

      try {
         customLayoutAdapter = (LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in creating layout adapter instance ", (Throwable)var5);
      } finally {
         LAYOUT_ADAPTER_IMPL = customLayoutAdapter;
      }
   }
}
