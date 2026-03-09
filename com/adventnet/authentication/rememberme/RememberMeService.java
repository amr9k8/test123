package com.adventnet.authentication.rememberme;

import com.adventnet.persistence.DataObject;
import java.util.Map;
import javax.security.auth.Subject;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface RememberMeService {
   void updateRememberMeInfo(HttpServletRequest var1, HttpServletResponse var2);

   Map<String, Object> hasValidAuthToken(HttpServletRequest var1);

   void removeRememberMeInfo(HttpServletRequest var1, HttpServletResponse var2);

   Subject constructSubject(Subject var1, Map<String, Object> var2, HttpServletRequest var3);

   DataObject getRememberMeDetails(String var1);
}
