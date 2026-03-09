package com.manageengine.ads.fw.common.reports.adapter;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import org.json.JSONObject;

public interface DataFetchAdapter {
   Object getReportsData(Long var1, String var2, ClientRequestHandler var3, boolean var4) throws Exception;

   Object getReportsData(Long var1, ClientRequestHandler var2) throws Exception;

   Object getReportsData(Long var1, Long var2, ClientRequestHandler var3) throws Exception;

   Object getReportsData(Long var1, JSONObject var2) throws Exception;

   Object getReportsData(Long var1, Long var2, JSONObject var3) throws Exception;

   Object constructQuery(Object var1) throws Exception;

   Object executeQuery(Object var1, Object var2) throws Exception;

   JSONObject transform(Object var1, Object var2) throws Exception;
}
