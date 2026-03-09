package com.adventnet.rss.impl;

import com.adventnet.rss.core.CategoryIF;
import com.adventnet.rss.core.ChannelBuilderException;
import com.adventnet.rss.core.ChannelBuilderIF;
import com.adventnet.rss.core.ChannelGroupIF;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.CloudIF;
import com.adventnet.rss.core.ImageIF;
import com.adventnet.rss.core.ItemEnclosureIF;
import com.adventnet.rss.core.ItemGuidIF;
import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemSourceIF;
import com.adventnet.rss.core.TextInputIF;
import java.net.URL;
import java.util.Date;
import java.util.Properties;

public class ChannelBuilder implements ChannelBuilderIF {
   public void init(Properties props) throws ChannelBuilderException {
   }

   public ChannelGroupIF createChannelGroup(String title) {
      return new ChannelGroup(title);
   }

   public ChannelIF createChannel(String title) {
      return new Channel(title);
   }

   public ItemIF createItem(ChannelIF channel, String title, String description, URL link) {
      ItemIF item = new Item(channel, title, description, link);
      if (channel != null) {
         channel.addItem(item);
      }

      return item;
   }

   public ImageIF createImage(String title, URL location, URL link) {
      return new Image(title, location, link);
   }

   public TextInputIF createTextInput(String title, String description, String name, URL link) {
      return new TextInput(title, description, name, link);
   }

   public CloudIF createCloud(String domain, int port, String path, String registerProcedure, String protocol) {
      return new Cloud(domain, port, path, registerProcedure, protocol);
   }

   public ItemSourceIF createItemSource(ItemIF item, String name, String location, Date timestamp) {
      return new ItemSource(item, name, location, timestamp);
   }

   public ItemEnclosureIF createItemEnclosure(ItemIF item, URL location, String type, int length) {
      return new ItemEnclosure(item, location, type, length);
   }

   public ItemGuidIF createItemGuid(ItemIF item, String location, boolean permaLink) {
      return new ItemGuid(item, location, permaLink);
   }

   public CategoryIF createCategory(CategoryIF parent, String title) {
      CategoryIF cat = new Category(title);
      if (parent != null) {
         parent.addChild(cat);
      }

      return cat;
   }

   public void close() throws ChannelBuilderException {
   }

   public void beginTransaction() throws ChannelBuilderException {
   }

   public void endTransaction() throws ChannelBuilderException {
   }

   public void update(Object obj) {
   }
}
