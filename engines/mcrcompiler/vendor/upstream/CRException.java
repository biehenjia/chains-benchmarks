package mcrcompiler;

import java.lang.Exception;

/**
 *
 * CRException
 *
 */

class CRException extends Exception {

  CRException() {
    super("Unknown CR error...");
  }

  CRException(String _sErrorDescription) {
    super(_sErrorDescription);
  }

  public String toString() {
    return "CR Exception: " + super.getMessage();
  }

}
