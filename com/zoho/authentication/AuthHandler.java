package com.zoho.authentication;

import com.adventnet.authentication.saml.SamlAuthHandler;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

public interface AuthHandler extends SamlAuthHandler {
   List getDynamicRoles(HttpServletRequest var1);

   String encryptPassword(String var1);

   String decryptPassword(String var1);

   String decryptPassword(String var1, HttpServletRequest var2);

   String getHashedPassword(String var1, String var2, String var3);

   String generateSalt(String var1);
}
