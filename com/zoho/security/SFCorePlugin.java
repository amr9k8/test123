package com.zoho.security;

import com.adventnet.iam.security.SecurityFilterProperties;
import java.io.IOException;
import org.xml.sax.SAXException;

public interface SFCorePlugin {
   void initRules(SecurityFilterProperties var1) throws SAXException, IOException;

   void clean();
}
