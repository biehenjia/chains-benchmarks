package mcrcompiler;

//
//
// CREx
//
//
class CREx extends CRObject {
  int iOpType;

  public CREx(Class numClass, int _iOpType) {
    super(numClass);
    iOpType = _iOpType;
  }

  public CREx(Class numClass, int _iOpType, CRObject _rArg1, CRObject _rArg2) {
    super(numClass);
    iOpType = _iOpType;
    iLength = 2;
    int iVarIndex1 = _rArg1.getVarIndex();
    int iVarIndex2 = _rArg2.getVarIndex();
    iVarIndex = iVarIndex1 > iVarIndex2 ? iVarIndex1 : iVarIndex2;
    rOperands = new CRObject[2];
    rOperands[0] = _rArg1;
    rOperands[1] = _rArg2;
  }

  public CREx(Class numClass, int _iOpType, CRObject _rArg) {
    super(numClass);
    iOpType = _iOpType;
    iLength = 1;
    iVarIndex = _rArg.getVarIndex();
    rOperands = new CRObject[2];
    rOperands[0] = _rArg;
  }

  public boolean isNotNumber() {
    return true;
  }

  public String toString() {
    return "CREx " + iOpType + super.toString();
  }

  CRObject Copy() {

    CRObject[] croTemp;

    CREx rNew = new CREx(myNumClass, iOpType);

    rNew.iLength = iLength;

    croTemp = new CRObject[iLength];

    for(int i = 0; i < iLength; i++) {
      croTemp[i] = rOperands[i].Copy();
    }

    if(bInited) {
      CRNum[] dTmpFast = new CRNum[iLength];
      boolean[] bTmpNotNum = new boolean[iLength];
      for(int i = 0; i < iLength; i++) {
        dTmpFast[i] = dFastValues[i];
        bTmpNotNum[i] = bNotNumber[i];
      }
      rNew.bInited = true;
      rNew.dFastValues = dTmpFast;
      //rNew.bNotNumber = bNotNumber; // THIS IS A BUG
      rNew.bNotNumber = bTmpNotNum;   // CORRECTION
    }

    rNew.rOperands = croTemp;

    return rNew;
  }

  CRObject AddTo(CRObject _pAdd) throws CRException { /* we assume that this.VarIndex >= _pAdd.VarIndex*/
    CREx rNew = new CREx(myNumClass, Addition, this, _pAdd);
    /*
       CRObject[] rOp = new CRObject[2];
       rOp[0] = Copy();
       rOp[1] = _pAdd.Copy();
       rNew.setOperands(rOp);
     */
    return rNew;

  }

  CRObject MulTo(CRObject _pMul) throws CRException { /* we assume that this.VarIndex >= _pMul.VarIndex*/
    CREx rNew = new CREx(myNumClass, Multiplication, this, _pMul);
    /*
       CRObject[] rOp = new CRObject[2];
       rOp[0] = Copy();
       rOp[1] = _pMul.Copy();
       rNew.setOperands(rOp);
     */
    return rNew;
  }

  CRObject InPower(CRObject _pPower) throws CRException {
    CREx rNew = new CREx(myNumClass, Power, this, _pPower);
    /*
       CRObject[] rOp = new CRObject[2];
       rOp[0] = Copy();
       rOp[1] = _pPower.Copy();
       rNew.setOperands(rOp);
     */
    return rNew;
  }

  CRObject Exp() throws CRException {
    CREx rNew = new CREx(myNumClass, Exp, this);
    /*
       CRObject rOp = new CRObject[1];
       rOp[0] = Copy();
       rNew.setOperands(rOp);
     */
    return rNew;
  }

  CRObject Ln() throws CRException {
    CREx rNew = new CREx(myNumClass, Ln, this);
    /*
       CRObject rOp = new CRObject[1];
       rOp[0] = Copy();
       rNew.setOperands(rOp);
     */
    return rNew;
  }

  CRObject Trig(int arg) throws CRException {
    return new CREx(myNumClass, arg, this);
  }

  void Shift(int _iVarIndex) {
    for(int i = 0; i < iLength; i++) {
      if(bNotNumber[i]) {
        rOperands[i].Shift(_iVarIndex);
        dFastValues[i] = rOperands[i].ValueOf();
      }
    }
  }

  CRNum ValueOf() {
    if(!bInited) {
      return ZERO;
    }
    switch(iOpType) {

      case Addition:
        return dFastValues[0].add(dFastValues[1]);
      case Subtraction:
        return dFastValues[0].subtract(dFastValues[1]);
      case Multiplication:
        return dFastValues[0].multiply(dFastValues[1]);
      case Division:
        return dFastValues[0].divide(dFastValues[1]);

      case Sin:
        return dFastValues[0].sin();
      case Cos:
        return dFastValues[0].cos();
      case Tg:
        return dFastValues[0].tan();
      case Ctg:
        return dFastValues[0].ctg();

      case Power:
        return dFastValues[0].pow(dFastValues[1]);
      case Ln:
        return dFastValues[0].log();
      case Exp:
        return dFastValues[0].exp();
    }
    return ZERO; // never can be
  }

}
