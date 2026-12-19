       IDENTIFICATION DIVISION.
       PROGRAM-ID. TRFCHK.
       AUTHOR. PAYMENTS-CORE.
      *----------------------------------------------------------------
      * TRFCHK - TRANSFER CHECK
      * CALLED FOR EVERY OUTGOING TRANSFER, FROM EVERY CHANNEL.
      * RETURNS THE DECISION, THE FEE AND THE TOTAL DEBIT.
      *
      * INPUT  DD TRFIN  - TRFREQ RECORDS
      * OUTPUT DD TRFOUT - TRFRSP RECORDS, ONE PER REQUEST
      *
      * CHANGE LOG
      * 1998-04  INITIAL VERSION
      * 2004-11  WALLET CHANNEL ADDED
      * 2011-06  FX FEE BY CHANNEL
      * 2017-02  DAILY LIMIT CHECK MOVED AFTER FUNDS CHECK
      *----------------------------------------------------------------
       ENVIRONMENT DIVISION.
       INPUT-OUTPUT SECTION.
       FILE-CONTROL.
           SELECT TRFIN  ASSIGN TO "TRFIN"
               ORGANIZATION IS LINE SEQUENTIAL
               FILE STATUS IS WS-IN-STATUS.
           SELECT TRFOUT ASSIGN TO "TRFOUT"
               ORGANIZATION IS LINE SEQUENTIAL
               FILE STATUS IS WS-OUT-STATUS.

       DATA DIVISION.
       FILE SECTION.
       FD  TRFIN.
           COPY TRFREQ.
       FD  TRFOUT.
       01  TRFOUT-REC                  PIC X(68).

       WORKING-STORAGE SECTION.
       01  WS-IN-STATUS                PIC XX.
       01  WS-OUT-STATUS               PIC XX.
       01  WS-EOF                      PIC X VALUE 'N'.
           88  END-OF-INPUT            VALUE 'Y'.
       01  WS-COUNTERS.
           05  WS-READ-CNT             PIC 9(7) VALUE 0.
           05  WS-WRITE-CNT            PIC 9(7) VALUE 0.
           COPY TRFWORK.
           COPY TRFRSP.

       PROCEDURE DIVISION.
       0000-MAIN.
           PERFORM 1000-INIT
           PERFORM 2000-PROCESS UNTIL END-OF-INPUT
           PERFORM 9000-TERM
           STOP RUN.

       1000-INIT.
           OPEN INPUT TRFIN
           IF WS-IN-STATUS NOT = '00'
               DISPLAY 'TRFCHK: OPEN TRFIN FAILED ' WS-IN-STATUS
                   UPON SYSERR
               MOVE 16 TO RETURN-CODE
               STOP RUN
           END-IF
           OPEN OUTPUT TRFOUT
           IF WS-OUT-STATUS NOT = '00'
               DISPLAY 'TRFCHK: OPEN TRFOUT FAILED ' WS-OUT-STATUS
                   UPON SYSERR
               MOVE 16 TO RETURN-CODE
               STOP RUN
           END-IF
           PERFORM 8000-READ.

       2000-PROCESS.
           INITIALIZE TRF-WORK
           MOVE SPACES TO RSP-DECISION RSP-REASON
           MOVE ZERO TO RSP-FEE RSP-TOTAL-DEBIT
           MOVE REQ-TXN-ID TO RSP-TXN-ID
           PERFORM 2100-VALIDATE
           IF RSP-REASON = SPACES
               PERFORM 2200-PRICE
               PERFORM 2300-LIMITS
           END-IF
           PERFORM 2900-WRITE
           PERFORM 8000-READ.

       2100-VALIDATE.
           EVALUATE TRUE
               WHEN REQ-AMT = ZERO
                   MOVE 'INVALID_AMOUNT' TO RSP-REASON
               WHEN REQ-FX-RATE = ZERO
                   MOVE 'INVALID_RATE' TO RSP-REASON
               WHEN REQ-CHANNEL NOT = 'MOB' AND NOT = 'IBK'
                                    AND NOT = 'WAL'
                   MOVE 'INVALID_CHANNEL' TO RSP-REASON
           END-EVALUATE
           IF RSP-REASON NOT = SPACES
               MOVE 'DECLINED' TO RSP-DECISION
           END-IF.

       2200-PRICE.
           COMPUTE WS-BASE-AMT = REQ-AMT * REQ-FX-RATE
           IF REQ-CCY = 'SGD'
               MOVE ZERO TO WS-FEE-RATE
           ELSE
               EVALUATE REQ-CHANNEL
                   WHEN 'WAL'
                       MOVE .0150 TO WS-FEE-RATE
                   WHEN OTHER
                       MOVE .0100 TO WS-FEE-RATE
               END-EVALUATE
           END-IF
           COMPUTE WS-FEE = WS-BASE-AMT * WS-FEE-RATE
           COMPUTE WS-TOTAL-DEBIT = WS-BASE-AMT + WS-FEE.

       2300-LIMITS.
           COMPUTE WS-PROJ-USED = REQ-DAILY-USED + WS-BASE-AMT
           EVALUATE TRUE
               WHEN WS-TOTAL-DEBIT > REQ-AVAIL-BAL
                   MOVE 'DECLINED' TO RSP-DECISION
                   MOVE 'INSUFFICIENT_FUNDS' TO RSP-REASON
               WHEN WS-PROJ-USED > REQ-DAILY-LIMIT
                   MOVE 'DECLINED' TO RSP-DECISION
                   MOVE 'DAILY_LIMIT' TO RSP-REASON
               WHEN OTHER
                   MOVE 'APPROVED' TO RSP-DECISION
                   MOVE 'OK' TO RSP-REASON
           END-EVALUATE
           MOVE WS-FEE TO RSP-FEE
           MOVE WS-TOTAL-DEBIT TO RSP-TOTAL-DEBIT.

       2900-WRITE.
           WRITE TRFOUT-REC FROM TRF-RESPONSE
           ADD 1 TO WS-WRITE-CNT.

       8000-READ.
           READ TRFIN
               AT END
                   SET END-OF-INPUT TO TRUE
               NOT AT END
                   ADD 1 TO WS-READ-CNT
           END-READ.

       9000-TERM.
           CLOSE TRFIN TRFOUT
           DISPLAY 'TRFCHK: READ ' WS-READ-CNT
                   ' WRITTEN ' WS-WRITE-CNT
               UPON SYSERR.
