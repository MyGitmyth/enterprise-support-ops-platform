import unittest
from pathlib import Path
from report import report
class ReportTest(unittest.TestCase):
    def test_fixture(self):
        r=report(Path(__file__).with_name("transactions.csv"))
        self.assertEqual((r["input_rows"],r["duplicate_ids"],r["rejected_rows"],r["accepted_rows"]),(8,1,2,5))
        p=next(x for x in r["services"] if x["service"]=="transaction-processor")
        self.assertEqual((p["transactions"],p["failed"],p["retrying"]),(3,1,1))
