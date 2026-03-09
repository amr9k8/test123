package com.adventnet.rss.core;

import java.net.URL;
import java.util.Date;
import java.util.Properties;

public interface ChannelBuilderIF {
   void init(Properties var1) throws ChannelBuilderException;

   ChannelGroupIF createChannelGroup(String var1);

   ChannelIF createChannel(String var1);

   ItemIF createItem(ChannelIF var1, String var2, String var3, URL var4);

   ImageIF createImage(String var1, URL var2, URL var3);

   TextInputIF createTextInput(String var1, String var2, String var3, URL var4);

   ItemSourceIF createItemSource(ItemIF var1, String var2, String var3, Date var4);

   ItemEnclosureIF createItemEnclosure(ItemIF var1, URL var2, String var3, int var4);

   ItemGuidIF createItemGuid(ItemIF var1, String var2, boolean var3);

   CloudIF createCloud(String var1, int var2, String var3, String var4, String var5);

   CategoryIF createCategory(CategoryIF var1, String var2);

   void close() throws ChannelBuilderException;

   void beginTransaction() throws ChannelBuilderException;

   void endTransaction() throws ChannelBuilderException;

   void update(Object var1) throws ChannelBuilderException;
}
