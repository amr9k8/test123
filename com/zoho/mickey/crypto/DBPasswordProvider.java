package com.zoho.mickey.crypto;

import com.zoho.mickey.exception.PasswordException;

public interface DBPasswordProvider extends PasswordProvider {
   @Override
   String getPassword(Object var1) throws PasswordException;

   String getEncryptedPassword(String var1) throws PasswordException;
}
