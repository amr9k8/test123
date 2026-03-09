package com.manageengine.ads.fw.i18n.translation;

import java.util.TimerTask;

public class CacheHandler extends TimerTask {
   @Override
   public void run() {
      TranslationHandler.isTimerDisabled = true;
      TranslationHandler.resultMapping.clear();
      this.cancel();
   }
}
