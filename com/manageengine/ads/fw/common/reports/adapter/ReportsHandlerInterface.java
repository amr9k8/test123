package com.manageengine.ads.fw.common.reports.adapter;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import org.json.JSONObject;

public interface ReportsHandlerInterface {
   int getOuterFrameData(JSONObject var1, ResponseBuilder var2, ClientRequestHandler var3) throws Exception;

   int getInnerFrameData(JSONObject var1, ResponseBuilder var2, ClientRequestHandler var3) throws Exception;
}
