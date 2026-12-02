package org.cis120.electiongame;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Administration collections, in presidential order. Names identify the base campaign cards. */
final class CampaignAdministrations {
    private CampaignAdministrations() { }

    static Map<String, List<String>> rosters() {
        Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
        add(result, "George Washington", "John Adams", "Thomas Jefferson",
                "Alexander Hamilton", "Henry Knox", "John Jay");
        add(result, "John Adams", "Thomas Jefferson", "Timothy Pickering",
                "Oliver Wolcott Jr.", "John Marshall", "Abigail Adams");
        add(result, "Thomas Jefferson", "George Clinton", "James Madison",
                "Albert Gallatin", "Henry Dearborn", "Nathaniel Macon");
        add(result, "James Madison", "Elbridge Gerry", "James Monroe",
                "Alexander J. Dallas", "Henry Clay", "John C. Calhoun");
        add(result, "James Monroe", "Daniel D. Tompkins", "John Quincy Adams",
                "William Crawford", "John C. Calhoun", "Smith Thompson");
        add(result, "John Quincy Adams", "John C. Calhoun", "Henry Clay",
                "Richard Rush", "Samuel L. Southard", "Daniel Webster");
        add(result, "Andrew Jackson", "Martin Van Buren", "Louis McLane",
                "Roger B. Taney", "Thomas Hart Benton", "Amos Kendall");
        add(result, "William Henry Harrison", "John Tyler", "Daniel Webster",
                "Thomas Ewing", "John J. Crittenden", "Henry Clay");
        add(result, "John Tyler", "John C. Calhoun", "Thomas Ewing",
                "Daniel Webster", "John Bell", "Francis Granger");
        add(result, "James K. Polk", "George M. Dallas", "James Buchanan",
                "William L. Marcy", "Stephen A. Douglas", "Lewis Cass");
        add(result, "Zachary Taylor", "Millard Fillmore", "John M. Clayton",
                "Thomas Ewing", "Reverdy Johnson", "John J. Crittenden");
        add(result, "Millard Fillmore", "Daniel Webster", "Thomas Corwin",
                "John J. Crittenden", "Henry Clay", "Stephen A. Douglas");
        add(result, "James Buchanan", "John C. Breckinridge", "Lewis Cass",
                "John Adams Dix", "Robert M.T. Hunter", "Nathan Clifford");
        add(result, "Abraham Lincoln", "Hannibal Hamlin", "William H. Seward",
                "Salmon P. Chase", "Simon Cameron", "Thaddeus Stevens");
        add(result, "Andrew Johnson", "William H. Seward", "James Harlan",
                "James Speed", "James Rood Doolittle", "Reverdy Johnson");
        add(result, "Ulysses S. Grant", "Schuyler Colfax", "Elihu Washburne",
                "George S. Boutwell", "Roscoe Conkling", "Oliver P. Morton");
        add(result, "Rutherford B. Hayes", "William A. Wheeler", "William M. Evarts",
                "John Sherman", "Carl Schurz", "James A. Garfield");
        add(result, "James A. Garfield", "Chester A. Arthur", "James G. Blaine",
                "William Windom", "Robert Todd Lincoln", "Wayne MacVeagh");
        add(result, "Chester A. Arthur", "Frederick T. Frelinghuysen", "Charles J. Folger",
                "William E. Chandler", "Robert Todd Lincoln", "George H. Pendleton");
        add(result, "Grover Cleveland", "Thomas A. Hendricks", "Thomas F. Bayard",
                "Daniel Manning", "William C. Whitney", "William F. Vilas");
        add(result, "Benjamin Harrison", "Levi P. Morton", "James G. Blaine",
                "William Windom", "Benjamin F. Tracy", "John Wanamaker");
        add(result, "William McKinley", "Garret Hobart", "John Hay",
                "Lyman J. Gage", "Mark Hanna", "Elihu Root");
        add(result, "Theodore Roosevelt", "Charles W. Fairbanks", "Elihu Root",
                "George B. Cortelyou", "William Howard Taft", "Henry Cabot Lodge");
        add(result, "William Howard Taft", "James S. Sherman", "Philander C. Knox",
                "Franklin MacVeagh", "George von Lengerke Meyer", "Joseph Gurney Cannon");
        add(result, "Woodrow Wilson", "Thomas R. Marshall", "William Jennings Bryan",
                "William Gibbs McAdoo", "Edward M. House", "Joseph P. Tumulty");
        add(result, "Warren G. Harding", "Calvin Coolidge", "Charles Evans Hughes",
                "Andrew Mellon", "Herbert Hoover", "Harry M. Daugherty");
        add(result, "George H. W. Bush", "Dan Quayle", "Lawrence Eagleburger",
                "Dick Cheney", "Jack Kemp", "Bob Dole");
        add(result, "Donald Trump", "Mike Pence", "Mike Pompeo",
                "Nikki Haley", "Jared Kushner", "Kevin McCarthy");
        return Collections.unmodifiableMap(result);
    }

    private static void add(Map<String, List<String>> result, String president,
            String first, String second, String third, String fourth, String fifth) {
        result.put(president, Collections.unmodifiableList(Arrays.asList(first, second, third, fourth, fifth)));
    }
}
