package com.zoho.mickey.dt;

import com.zoho.mickey.Initializable;
import com.zoho.mickey.exception.KeyModificationException;
import java.util.Map;

public interface DTKeyModifier extends Initializable {
   boolean changeKey(String var1, String var2) throws KeyModificationException;

   boolean sanitize(String var1, String var2, Map<String, String> var3) throws KeyModificationException;

   boolean cleanUp(String var1, String var2, boolean var3) throws KeyModificationException;
}
