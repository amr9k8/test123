package com.adventnet.webclient.xml;

import com.adventnet.webclient.ClientException;
import java.io.File;
import java.util.Properties;
import org.w3c.dom.Element;

public interface XmlAction {
   Element getRootElement(Properties var1) throws ClientException;

   File getXslFile(Properties var1);
}
