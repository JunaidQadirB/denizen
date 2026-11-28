// Prints the window number of the largest window owned by a process name.
import CoreGraphics
let name = CommandLine.arguments[1]
let all = CGWindowListCopyWindowInfo([.optionAll], kCGNullWindowID) as! [[String: Any]]
let wins = all.filter { ($0["kCGWindowOwnerName"] as? String) == name }
  .map { w -> (Int, Double) in
    let b = w["kCGWindowBounds"] as! [String: Any]
    return (w["kCGWindowNumber"] as! Int, (b["Width"] as! Double) * (b["Height"] as! Double))
  }
if let best = wins.max(by: { $0.1 < $1.1 }) { print(best.0) }
