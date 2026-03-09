package com.adventnet.sym.adsm.common.webclient.selfservice.interfaces;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public interface ChangePassword {
   JSONObject excute(HttpServletRequest var1, HttpServletResponse var2) throws Exception;
}
