      *----------------------------------------------------------------
      * TRFREQ - TRANSFER CHECK REQUEST RECORD (107 BYTES)
      * AMOUNTS ARE UNSIGNED DISPLAY WITH IMPLIED DECIMALS.
      * REQ-FX-RATE CONVERTS REQ-CCY TO SGD (1.000000 FOR SGD).
      *----------------------------------------------------------------
       01  TRF-REQUEST.
           05  REQ-TXN-ID              PIC X(12).
           05  REQ-CUST-ID             PIC X(10).
           05  REQ-CHANNEL             PIC X(3).
           05  REQ-PAYEE-ID            PIC X(10).
           05  REQ-PAYEE-AGE-HRS       PIC 9(5).
           05  REQ-PAYEE-TXN-CNT       PIC 9(5).
           05  REQ-CCY                 PIC X(3).
           05  REQ-AMT                 PIC 9(9)V99.
           05  REQ-FX-RATE             PIC 9(3)V9(6).
           05  REQ-AVAIL-BAL           PIC 9(11)V99.
           05  REQ-DAILY-USED          PIC 9(11)V99.
           05  REQ-DAILY-LIMIT         PIC 9(11)V99.
