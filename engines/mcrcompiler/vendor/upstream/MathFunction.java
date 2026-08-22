package mcrcompiler;

//
//
// MathFunction
//
//
class MathFunction {

  static int factorial(int arg) throws CRException {
    int i = 1;
    int j;

    if(arg < 0) {
      throw new CRException("Illegal argument for factorial ...");
    }

    for(j = 1; j <= arg; j++) {
      i *= j;

    }
    return i;
  }

  static int C(int n, int k) throws CRException {
    int res;

    try {
      res = factorial(n) / (factorial(k) * factorial(n - k));
    } catch(CRException _e) {
      throw _e;
    }

    return res;
  }

  static int min(int a, int b) {

    return a < b ? a : b;
  }

  static int max(int a, int b) {

    return a > b ? a : b;
  }

}
