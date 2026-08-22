package mcrcompiler;

import java.util.Hashtable;

class MemoryClassLoader extends ClassLoader {
  public synchronized Class loadClass(byte [] data) {
      return defineClass(null, data, 0, data.length);
  }
}