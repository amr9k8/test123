package com.manageengine.idmf.fw.export;

import org.json.JSONArray;
import org.json.JSONObject;

public class IDMExportInterface {
   public interface DataHandler {
      String handleValue(String var1, String var2, Object var3, IDMReportExporter.ExportConfig var4);
   }

   public interface DataProvider {
      void init(JSONObject var1) throws Exception;

      JSONArray getExportColumns(JSONObject var1) throws Exception;

      void constructSelectQuery(JSONObject var1) throws Exception;

      void onStart(IDMReportExporter.ExportConfig var1) throws Exception;

      void onException(Exception var1);
   }
}
