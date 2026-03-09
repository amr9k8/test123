package com.manageengine.ads.fw.common.table.model;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import java.io.IOException;
import java.io.Serializable;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public interface ADSUITableModel extends Serializable {
   void execute(ClientRequestHandler var1, JSONObject var2, ResponseBuilder var3) throws IOException, BaseStatusCode;

   BaseClientTableRequestHandler loadRequestHandler(JSONObject var1, Locale var2) throws BaseStatusCode;

   void preAction(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ResponseBuilder var3) throws BaseStatusCode;

   ClientTableDataAdapter loadAdapter(ClientRequestHandler var1, BaseClientTableRequestHandler var2) throws BaseStatusCode;

   void initializeDataAdapters(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3, ResponseBuilder var4);

   void selectColumnsForTable(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3) throws BaseStatusCode, JSONException;

   void addSortColumnsForTable(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3) throws BaseStatusCode, JSONException;

   void updateAdapterSettings(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3);

   void addCriteriaForTable(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3, ResponseBuilder var4) throws JSONException, BaseStatusCode;

   void finalizeSelectQuery(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3, ResponseBuilder var4);

   JSONArray loadResult(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3, ResponseBuilder var4) throws BaseStatusCode, JSONException;

   JSONArray postProcessResult(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ClientTableDataAdapter var3, ResponseBuilder var4, JSONArray var5) throws BaseStatusCode, JSONException;

   JSONArray customizeSearchResults(ClientRequestHandler var1, BaseClientTableRequestHandler var2, JSONArray var3) throws BaseStatusCode;

   void postAction(ClientRequestHandler var1, BaseClientTableRequestHandler var2, ResponseBuilder var3) throws BaseStatusCode;
}
