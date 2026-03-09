package com.zoho.mickey.crypto;

import com.zoho.mickey.exception.PasswordException;

public interface PasswordProvider {
   String getPassword(Object var1) throws PasswordException;
}
