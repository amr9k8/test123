package com.adventnet.authentication.twofactor;

import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class TwoFactorAuthImpl implements TwoFactorAuth {
   @Override
   public boolean handle(Long userId, ServletRequest request, ServletResponse response) throws Exception {
      return true;
   }

   @Override
   public boolean validate(Long userId, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return false;
   }
}
