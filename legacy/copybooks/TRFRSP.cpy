      *----------------------------------------------------------------
      * TRFRSP - TRANSFER CHECK RESPONSE RECORD (68 BYTES)
      *----------------------------------------------------------------
       01  TRF-RESPONSE.
           05  RSP-TXN-ID              PIC X(12).
           05  FILLER                  PIC X VALUE SPACE.
           05  RSP-DECISION            PIC X(8).
           05  FILLER                  PIC X VALUE SPACE.
           05  RSP-REASON              PIC X(20).
           05  FILLER                  PIC X VALUE SPACE.
           05  RSP-FEE                 PIC 9(7).99.
           05  FILLER                  PIC X VALUE SPACE.
           05  RSP-TOTAL-DEBIT         PIC 9(11).99.
