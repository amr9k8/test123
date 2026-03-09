package com.adventnet.sym.adsm.common.webclient.accounts.interfaces;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface PasswordSelfService {
   JSONObject excute(HttpServletRequest var1) throws Exception;
}
