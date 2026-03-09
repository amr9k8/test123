package com.adventnet.customview.service;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;

public interface ServiceProvider {
   String getServiceName();

   void setCustomViewManagerContext(CustomViewManagerContext var1);

   void setNextServiceProvider(ServiceProvider var1);

   ViewData process(CustomViewRequest var1) throws CustomViewException;

   void cleanup();
}
