package com.manageengine.idmf.fw.iamapps.server.interfaces;

import org.json.JSONObject;

public interface AuthenticationInterface {
   boolean authenticate(JSONObject var1) throws Exception;
}
