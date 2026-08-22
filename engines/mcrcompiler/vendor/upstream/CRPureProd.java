package mcrcompiler;

class CRPureProd extends CRObject {

  CRPureProd(Class numClass, int _iVarIndex) {
    super(numClass, _iVarIndex);
  }

  CRPureProd(Class numClass) {
    super(numClass);
  }

  public boolean isNotNumber() {
    return true;
  }

  public String toString() {
    return "CRPureProd" + super.toString();
  }

  CRObject Copy() {

    CRObject[] croTemp;

    CRPureProd rNew = new CRPureProd(myNumClass, iVarIndex);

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
    //System.out.println("CRPureProd.AddTo()");
    return new CREx(myNumClass, CREx.Addition, this, _pAdd);
    //throw new CRException("Illegal operation +(CRPureProd,CRPureProd)");
  }

  CRObject MulTo(CRObject _pMul) throws CRException { /* we assume that this.VarIndex >= _pMul.VarIndex*/
    CRObject croResult = this.Copy();
    CRObject[] croTemp;
    int i, iL;

    //System.out.println("");
    if(iVarIndex != _pMul.getVarIndex()) { /*_pMul can be interpreted as number*/

      if(rOperands[0].getVarIndex() > _pMul.getVarIndex()) {
        try {
          croResult.rOperands[0] = rOperands[0].MulTo(_pMul);
        } catch(CRException _e) {
          throw _e;
        }
      }

      else {
        try {
          croResult.rOperands[0] = _pMul.MulTo(rOperands[0]);
        } catch(CRException _e) {
          throw _e;
        }
      }

    } else { //Main variables are equal
      if(_pMul instanceof CRPureProd) {
        croTemp = _pMul.getOperands();
        iL = _pMul.getLength();

        if(iLength >= iL) {
          //this.iLength is bigger
          for(i = 0; i < iL; i++) {
            if(rOperands[i].getVarIndex() > croTemp[i].getVarIndex()) {

              //MulTo from rOperand[0] has to be called
              try {
                croResult.rOperands[i] = rOperands[i].MulTo(croTemp[i]);
              } catch(CRException _e) {
                throw _e;
              }
            }

            else {

              //MulTo from croTemp[i] has to be called
              try {
                croResult.rOperands[i] = croTemp[i].MulTo(rOperands[i]);
              } catch(CRException _e) {
                throw _e;
              }
            }

          } //for

        } else {
          //_pMul.iLength is bigger
          for(i = 0; i < iLength; i++) {
            if(rOperands[i].getVarIndex() > croTemp[i].getVarIndex()) {

              //MulTo from rOperand[0] has to be called
              try {
                croTemp[i] = rOperands[i].MulTo(croTemp[i]);
              } catch(CRException _e) {
                throw _e;
              }
            }

            else {

              //MulTo from croTemp[i] has to be called
              try {
                croTemp[i] = croTemp[i].MulTo(rOperands[i]);
              } catch(CRException _e) {
                throw _e;
              }
            }

          } //for

          croResult.rOperands = croTemp;
        } //length comparision
      } else
      if(_pMul instanceof CRTrig) {
        return _pMul.MulTo(this).SelfSimplify();
      } else { /*Not PureProd and not CRTrig*/
        return new CREx(myNumClass, CRObject.Multiplication, this, _pMul);
      }
    }
    /*else*/

    return croResult.SelfSimplify();
  }

  CRObject InPower(CRObject _pPower) throws CRException {
    // Only CRNumber and CRPureSum are possible in _pPower
    CRObject croResult = this.Copy();
    CRObject[] croTemp;
    CRObject[] croTemp1;
    CRObject crTemp, crTemp1, crTemp2, crTemp3, crTemp4; ;
    CRObject crS1, crS2;
    int m, n, i, fLength, Count, Count1, Count2;
    int Bound11, Bound12, Bound21, Bound22;

    if(iVarIndex > _pPower.getVarIndex()) {
      //Like with constant ;)
      for(i = 0; i < iLength; i++) {
        try {
          croResult.rOperands[i] = rOperands[i].InPower(_pPower);
        } catch(CRException _e) {
          throw _e;
        }
      }

    } else
    if(iVarIndex == _pPower.getVarIndex()) { //CRPureProd ^ CRPureSum
      if(_pPower instanceof CRPureSum) {
        croTemp1 = _pPower.getOperands();

        fLength = iLength + _pPower.getLength() - 1;
        croTemp = new CRObject[fLength];
        m = MathFunction.min(iLength, _pPower.getLength()) - 1;
        n = MathFunction.max(iLength, _pPower.getLength()) - 1;

        for(Count = 0; Count < fLength; Count++) {
          crS1 = new CRNumber(myNumClass, ONE);
          Bound11 = MathFunction.max(0, Count - m);
          Bound12 = MathFunction.min(Count, n);

          for(Count1 = Bound11; Count1 <= Bound12; Count1++) {
            crS2 = new CRNumber(myNumClass, ONE);
            Bound21 = Count - Count1;
            Bound22 = MathFunction.min(Count, m);

            for(Count2 = Bound21; Count2 <= Bound22; Count2++) {
              crTemp1 = croTemp1[Count2].MulTo(new CRNumber(myNumClass, CRNumFactory.newNum(myNumClass, Integer.toString(MathFunction.C(Count1, Count - Count2)))));
              crTemp2 = crTemp1.MulTo(new CRNumber(myNumClass, CRNumFactory.newNum(myNumClass, Integer.toString(MathFunction.C(Count, Count1)))));
              crTemp3 = rOperands[Count1].InPower(crTemp2);

              if(crS2.getVarIndex() < crTemp3.getVarIndex()) {

                try {
                  crTemp = crTemp3.MulTo(crS2);
                } catch(CRException _e) {
                  throw _e;
                }
              }

              else {

                try {
                  crTemp = crS2.MulTo(crTemp3);
                } catch(CRException _e) {
                  throw _e;
                }
              }

              crS2 = crTemp.Copy();
            }

            if(crS1.getVarIndex() < crS2.getVarIndex()) {

              try {
                crTemp4 = crS2.MulTo(crS1);
              } catch(CRException _e) {
                throw _e;
              }
            }

            else {

              try {
                crTemp4 = crS1.MulTo(crS2);
              } catch(CRException _e) {
                throw _e;
              }
            }

            crS1 = crTemp4.Copy();
          }
          croTemp[Count] = crS1.Copy();
        }

        croResult.rOperands = croTemp;
        croResult.iLength = fLength;
      } else {

        /* throw new CRException("Illegal operation CRPureProd ^ ...");*/
        return new CREx(myNumClass, CRObject.Power, this, _pPower).SelfSimplify();
      }

    } else {

      /*throw new CRException("Illegal operation CRPureProd ^ ...");*/
      return new CREx(myNumClass, CRObject.Power, this, _pPower).SelfSimplify();
    }

    return croResult.SelfSimplify();
  }

  CRObject Ln() throws CRException {
    CRObject[] croTemp;
    CRObject crResult;
    int i;

    croTemp = new CRObject[iLength];

    for(i = 0; i < iLength; i++) {

      try {
        croTemp[i] = rOperands[i].Ln();
      } catch(CRException _e) {
        throw _e;
      }
    }

    crResult = new CRPureSum(myNumClass, iVarIndex);
    crResult.setLength(iLength);
    crResult.setOperands(croTemp);

    return crResult.SelfSimplify();
  }

  CRObject Exp() throws CRException {
    /*  throw new CRException("Illegal operation : exp(CRPureProd) ...");*/
    return new CREx(myNumClass, CRObject.Exp, this).SelfSimplify();
  }

  CRObject Trig(int arg) throws CRException {
    /*throw new CRException("Wrong operation Trig(PureProd)");*/
    if(arg == CRObject.Sin) {
      return new CREx(myNumClass, CRObject.Sin, this).SelfSimplify();
    }
    if(arg == CRObject.Cos) {
      return new CREx(myNumClass, CRObject.Cos, this).SelfSimplify();
    }
    if(arg == CRObject.Tg) {
      return new CREx(myNumClass, CRObject.Tg, this).SelfSimplify();
    }
    if(arg == CRObject.Ctg) {
      return new CREx(myNumClass, CRObject.Ctg, this).SelfSimplify();
    }
    throw new CRException("CRTrig.Trig(): unknown operation");
  }

  void Shift(int _iVarIndex) {
    if(iVarIndex > _iVarIndex) {
      for(int i = 0; i < iLength; i++) {
        if(bNotNumber[i]) {
          rOperands[i].Shift(_iVarIndex);
          dFastValues[i] = rOperands[i].ValueOf();
        }
      }
    } else if(iVarIndex == _iVarIndex) {
      for(int i = 0; i < iLength - 1; i++) {
        dFastValues[i] = dFastValues[i].multiply(dFastValues[i + 1]);
      }
    }
  }

  CRObject SelfSimplify() {
    CRObject res;
    int i, j;
    int Hit = -1;
    CRObject[] croaTemp;

    for(i = iLength - 1; i >= 0; i--) {
      if((rOperands[i] instanceof CRNumber)
         && (rOperands[i].ValueOf().compareTo(ZERO) == 0)) {
        Hit = i;

      }
    }
    if(Hit == 0) {
      res = new CRNumber(myNumClass, ZERO);
    } else
    if(Hit > 0) {
      croaTemp = new CRObject[Hit + 2];
      for(i = 0; i <= Hit; i++) {
        croaTemp[i] = rOperands[i];

      }
      rOperands = croaTemp;
      iLength = Hit + 1;

      res = this;
    } else {
      j = iLength - 1;

      while((j > 0)
            && (rOperands[j] instanceof CRNumber)
            && (rOperands[j].ValueOf().compareTo(ONE) == 0)) {
        j--;

      }
      if(j == 0) {
        res = rOperands[0].Copy();
      } else {
        croaTemp = new CRObject[j + 1];
        for(i = 0; i <= j; i++) {
          croaTemp[i] = rOperands[i];

        }
        rOperands = croaTemp;
        iLength = j + 1;

        res = this;
      }
    }

    return res;
  }

  /*
  CRObject SelfSimplify() {
    CRObject res;
    int i, j;
    int Hit = -1;
    CRObject[] croaTemp;

    for(i = 0; i < iLength; i++) {
      if((rOperands[i] instanceof CRNumber)
         && (rOperands[i].ValueOf() == 0)) {
        Hit = i;

      }
    }
    if(Hit == 0) {
      res = new CRNumber(0);
    } else
    if(Hit > 0) {
      croaTemp = new CRObject[Hit + 1];
      for(i = 0; i <= Hit; i++) {
        croaTemp[i] = rOperands[i];

      }
      rOperands = croaTemp;
      iLength = Hit + 1;

      res = this;
    } else {
      j = iLength - 1;

      while((j > 0)
            && (rOperands[j] instanceof CRNumber)
            && (rOperands[j].ValueOf() == 1)) {
        j--;

      }
      if(j == 0) {
        res = rOperands[0].Copy();
      } else {
        croaTemp = new CRObject[j + 1];
        for(i = 0; i <= j; i++) {
          croaTemp[i] = rOperands[i];

        }
        rOperands = croaTemp;
        iLength = j + 1;

        res = this;
      }
    }

    return res;
  }
  */

}
