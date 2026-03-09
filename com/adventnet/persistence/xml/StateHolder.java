package com.adventnet.persistence.xml;

import com.adventnet.persistence.DataObject;

public interface StateHolder {
   void set(Object var1);

   DataObject get();
}
