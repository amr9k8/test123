package com.adventnet.authentication.twofactor;

import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface TwoFactorAuth {
   boolean handle(Long var1, ServletRequest var2, ServletResponse var3) throws Exception;

   boolean validate(Long var1, HttpServletRequest var2, HttpServletResponse var3) throws Exception;
}
