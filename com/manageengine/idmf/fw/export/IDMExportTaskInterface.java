package com.manageengine.idmf.fw.export;

import java.io.BufferedWriter;
import java.io.OutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMExportTaskInterface {
   String getBasePath();

   String getLogoPath(String... var1);

   void deleteLogoFile();

   OutputStream getOutputStreamObj(JSONObject var1);

   void setCurrentUserID(long var1);

   JSONObject getDateTimeFormat();

   JSONArray getExportCustomHeaders(JSONObject var1);

   void fillHTMLNoData(BufferedWriter var1, HTMLExporter var2);
}
