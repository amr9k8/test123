package com.adventnet.sym.adsm.common.webclient.selfservice.interfaces;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONException;
import org.json.JSONObject;

public interface Enrollment {
   JSONObject excute(HttpServletRequest var1) throws JSONException;

   JSONObject register(HttpServletRequest var1) throws JSONException;
}
