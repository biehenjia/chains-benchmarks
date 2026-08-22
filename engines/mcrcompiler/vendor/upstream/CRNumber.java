package mcrcompiler;

class CRNumber extends CRObject {

  CRNumber(Class numClass, CRNum _dValue) {
    super(numClass);
    iVarIndex = -1;
    dValue = _dValue;
  }

  CRObject Copy() {
    return new CRNumber(myNumClass, dValue);
  }

  public String toString() {
    return String.valueOf(dValue);
  }

  CRObject AddTo(CRObject _pAdd) throws CRException {

    if(!(_pAdd instanceof CRNumber)) {
      throw new CRException("Attempt to add to CRNumber non-CRNumber");
    }

    return new CRNumber(myNumClass, dValue.add(_pAdd.ValueOf()));
  }

  CRObject MulTo(CRObject _pMul) throws CRException {

    if(!(_pMul instanceof CRNumber)) {
      throw new CRException("Attempt to mul CRNumber by non-CRNumber");
    }

    return new CRNumber(myNumClass, dValue.multiply(_pMul.ValueOf()));
  }

  CRObject InPower(CRObject _pPower) throws CRException {

    if(_pPower instanceof CRNumber) {
      return new CRNumber(myNumClass, dValue.pow(_pPower.ValueOf()));
    }

    if(_pPower instanceof CRPureSum) {
      CRObject[] rArray = new CRObject[_pPower.getLength()];
      for(int i = 0; i < _pPower.getLength(); i++) {
        rArray[i] = InPower(_pPower.getOperand(i));
      }
      CRPureProd rResult = new CRPureProd(myNumClass, _pPower.getVarIndex());
      rResult.setOperands(rArray);
      rResult.setLength(_pPower.getLength());
      return rResult;
    }
    // otherwise
    throw new CRException("Attempt to power CRNumber to non-CRNumber and non-CRPureSum");
  }

  CRObject Ln() throws CRException {
    CRNum dTemp;

    try {
      dTemp = dValue.log();
    } catch(ArithmeticException _e) {
      throw new CRException("Wrong argument for ln ...");
    }

    return new CRNumber(myNumClass, dTemp);
  }

  CRObject Exp() throws CRException {
    return new CRNumber(myNumClass, dValue.exp());
  }

  CRObject Trig(int arg) throws CRException {
    if(arg == CRObject.Sin) {
      return new CRNumber(myNumClass, dValue.sin());
    } else
    if(arg == CRObject.Cos) {
      return new CRNumber(myNumClass, dValue.cos());
    } else
    if(arg == CRObject.Tg) {
      return new CRNumber(myNumClass, dValue.tan());
    } else
    if(arg == CRObject.Ctg) {
      return new CRNumber(myNumClass, dValue.ctg());
    } else {
      throw new CRException("Wrong type of operation");
    }
  }

  CRNum ValueOf() {
    return dValue;
  }

  void Shift(int _iVarIndex) {
  }

  boolean isNotNumber() {
    return false;
  }

  CRNum Init() {
    return dValue;
  }
}
