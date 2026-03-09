package com.manageengine.ads.fw.websocket;

import javax.websocket.Session;
import org.json.JSONArray;
import org.json.JSONObject;

public interface WebsocketInterface {
   JSONArray getWebSocketData(Long var1, JSONObject var2) throws Exception;

   JSONArray onWebClientMessage(Session var1, Long var2, JSONObject var3) throws Exception;
}
