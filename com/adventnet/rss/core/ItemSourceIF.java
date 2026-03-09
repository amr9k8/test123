package com.adventnet.rss.core;

import java.util.Date;

public interface ItemSourceIF extends WithNameMIF {
   String getLocation();

   void setLocation(String var1);

   Date getTimestamp();

   void setTimestamp(Date var1);
}
