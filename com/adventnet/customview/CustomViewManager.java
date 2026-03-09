package com.adventnet.customview;

public interface CustomViewManager {
   ViewData getData(CustomViewRequest var1) throws CustomViewException;

   CustomViewManagerContext getCustomViewManagerContext();
}
