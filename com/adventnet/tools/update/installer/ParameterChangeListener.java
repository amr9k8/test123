package com.adventnet.tools.update.installer;

import java.util.EventListener;

public interface ParameterChangeListener extends EventListener {
   void parameterChanged(ParameterObject var1);

   void setParameterObject(ParameterObject var1);

   void destroy();
}
