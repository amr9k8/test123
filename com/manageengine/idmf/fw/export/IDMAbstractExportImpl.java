package com.manageengine.idmf.fw.export;

import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMAbstractExportImpl implements IDMExportInterface.DataProvider, IDMExportInterface.DataHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMAbstractExportImpl.class.getName());

   @Override
   public void init(JSONObject exportDetails) throws Exception {
   }

   @Override
   public JSONArray getExportColumns(JSONObject exportDetails) throws Exception {
      return null;
   }

   @Override
   public void constructSelectQuery(JSONObject exportDetails) throws Exception {
   }

   @Override
   public String handleValue(String columnName, String columnDisplayName, Object value, IDMReportExporter.ExportConfig exportConfig) {
      return value.toString();
   }

   @Override
   public void onStart(IDMReportExporter.ExportConfig exportConfig) throws Exception {
   }

   @Override
   public void onException(Exception e) {
   }
}
