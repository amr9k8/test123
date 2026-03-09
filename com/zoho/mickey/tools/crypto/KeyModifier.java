package com.zoho.mickey.tools.crypto;

import com.zoho.mickey.exception.KeyModificationException;

public interface KeyModifier {
   void changeKey(String var1) throws KeyModificationException;
}
