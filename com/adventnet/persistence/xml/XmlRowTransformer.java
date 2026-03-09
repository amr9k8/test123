package com.adventnet.persistence.xml;

import com.adventnet.persistence.Row;
import java.util.Map;
import org.xml.sax.Attributes;

public interface XmlRowTransformer {
   Row createRow(String var1, Attributes var2);

   void setDisplayNames(String var1, Map var2);

   void setColumnNames(String var1, Map var2);
}
