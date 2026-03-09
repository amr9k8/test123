package com.adventnet.sym.adsm.common.webclient.accounts.interfaces;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface VerifyUser {
   JSONObject excute(HttpServletRequest var1, String var2) throws Exception;
}
