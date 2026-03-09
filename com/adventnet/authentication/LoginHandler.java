package com.adventnet.authentication;

import javax.security.auth.Subject;
import javax.servlet.http.HttpServletRequest;

public interface LoginHandler {
   boolean authenticate(HttpServletRequest var1, Subject var2, Credential var3);
}
